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
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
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
        buttons.getFirst().onPress(new MouseButtonInfo(0, 0));
    }

    /**
     * Renders a frame and saves it as 'screenshots/0000_name.png', numbered in the order they're taken.
     */
    public Path takeScreenshot(String name){
        String fileName = String.format(Locale.ROOT, "%04d_%s.png", this.screenshots++, name);
        CompletableFuture<Path> saved = this.computeOnClient(client -> {
            // Cleared like the client clears it before each frame
            RenderTarget target = client.getMainRenderTarget();
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(), 0, target.getDepthTexture(), 1.0);
            client.gameRenderer.render(DeltaTracker.ONE, true);
            CompletableFuture<Path> future = new CompletableFuture<>();
            Path file = client.gameDirectory.toPath().resolve("screenshots").resolve(fileName);
            Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> save(image, file, future));
            return future;
        });
        // The image arrives once the GPU is done with it
        while(!saved.isDone())
            this.waitTick();
        return saved.join();
    }

    private static void save(NativeImage image, Path file, CompletableFuture<Path> future){
        try(image){
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
            future.complete(file);
        }catch(IOException e){
            future.completeExceptionally(e);
        }
    }
}
