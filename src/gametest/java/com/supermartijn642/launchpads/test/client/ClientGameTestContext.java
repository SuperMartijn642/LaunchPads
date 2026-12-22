package com.supermartijn642.launchpads.test.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.FogParameters;
import net.minecraft.network.chat.Component;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What a client game test can do with the client. All methods are to be called from the test thread.
 */
public class ClientGameTestContext {

    private final TestInput input = new TestInput(this);
    private int screenshots;

    public <T> T computeOnClient(Function<Minecraft,T> function){
        return ClientTestRunner.onClient(function);
    }

    public void runOnClient(Consumer<Minecraft> action){
        this.computeOnClient(client -> {
            action.accept(client);
            return null;
        });
    }

    public void waitTick(){
        ClientTestRunner.endTurn();
    }

    public void waitTicks(int ticks){
        for(int i = 0; i < ticks; i++)
            this.waitTick();
    }

    /**
     * @return the number of ticks waited
     */
    public int waitFor(Predicate<Minecraft> predicate, int timeout){
        for(int i = 0; i < timeout; i++){
            if(this.computeOnClient(predicate::test))
                return i;
            this.waitTick();
        }
        if(!this.computeOnClient(predicate::test))
            throw new AssertionError("Timed out waiting for predicate");
        return timeout;
    }

    public TestInput getInput(){
        return this.input;
    }

    public TestWorldBuilder worldBuilder(){
        return new TestWorldBuilder(this);
    }

    public void clickScreenButton(String translationKey){
        this.runOnClient(client -> pressButton(client, translationKey));
        this.waitTick();
    }

    static void pressButton(Minecraft client, String translationKey){
        Screen screen = client.screen;
        String text = Component.translatable(translationKey).getString();
        List<AbstractButton> buttons = new ArrayList<>();
        for(GuiEventListener child : screen.children()){
            if(child instanceof LayoutElement element)
                element.visitWidgets(widget -> {
                    if(widget instanceof AbstractButton button && button.getMessage().getString().equals(text))
                        buttons.add(button);
                });
        }
        if(buttons.isEmpty())
            throw new AssertionError("No button '%s' on %s".formatted(text, screen.getClass().getSimpleName()));
        buttons.getFirst().onPress();
    }

    /**
     * Renders a frame and saves it as 'screenshots/0000_name.png', numbered in the order they're taken.
     */
    public Path takeScreenshot(String name){
        String fileName = String.format(Locale.ROOT, "%04d_%s.png", this.screenshots++, name);
        return this.computeOnClient(client -> {
            // Set up like the client sets it up before each frame
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            RenderTarget target = client.getMainRenderTarget();
            target.bindWrite(true);
            RenderSystem.setShaderFog(FogParameters.NO_FOG);
            RenderSystem.enableCull();
            client.gameRenderer.render(DeltaTracker.ONE, true);
            Path file = client.gameDirectory.toPath().resolve("screenshots").resolve(fileName);
            target.unbindWrite();
            save(Screenshot.takeScreenshot(target), file);
            return file;
        });
    }

    private static void save(NativeImage image, Path file){
        try(image){
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
        }catch(IOException e){
            throw new UncheckedIOException(e);
        }
    }
}
