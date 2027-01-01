package com.supermartijn642.launchpads.test.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.launchpads.test.mixin.KeyboardHandlerAccessor;
import com.supermartijn642.launchpads.test.mixin.MouseHandlerAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * Keyboard and mouse input for a client game test, given to the game's input handlers.
 */
public class TestInput {

    private final ClientGameTestContext context;
    private final Set<InputConstants.Key> keysDown = new HashSet<>();

    TestInput(ClientGameTestContext context){
        this.context = context;
    }

    public void holdKey(Function<Options,KeyMapping> key){
        this.hold(this.context.computeOnClient(client -> key.apply(client.options).getKey()));
    }

    public void releaseKey(Function<Options,KeyMapping> key){
        this.release(this.context.computeOnClient(client -> key.apply(client.options).getKey()));
    }

    public void pressKey(int keyCode){
        InputConstants.Key key = InputConstants.Type.KEYSYM.getOrCreate(keyCode);
        this.hold(key);
        this.release(key);
        this.context.waitTick();
    }

    public void holdMouse(int button){
        this.hold(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    public void releaseMouse(int button){
        this.release(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    public void pressMouse(int button){
        this.holdMouse(button);
        this.releaseMouse(button);
        this.context.waitTick();
    }

    public void setCursorPos(double x, double y){
        this.context.runOnClient(client -> ((MouseHandlerAccessor)client.mouseHandler).launchpadsTest$onMove(client.getWindow().handle(), x, y));
    }

    public void scroll(double amount){
        this.scroll(0, amount);
    }

    public void scroll(double xAmount, double yAmount){
        this.context.runOnClient(client -> ((MouseHandlerAccessor)client.mouseHandler).launchpadsTest$onScroll(client.getWindow().handle(), xAmount, yAmount));
    }

    public void resizeWindow(int width, int height){
        this.context.runOnClient(client -> {
            ((TestWindow)(Object)client.getWindow()).launchpadsTest$resize(width, height);
            client.resizeDisplay();
        });
    }

    private void hold(InputConstants.Key key){
        if(this.keysDown.add(key))
            this.send(key, InputConstants.PRESS);
    }

    private void release(InputConstants.Key key){
        if(this.keysDown.remove(key))
            this.send(key, InputConstants.RELEASE);
    }

    private void send(InputConstants.Key key, int action){
        this.context.runOnClient(client -> {
            long window = client.getWindow().handle();
            if(key.getType() == InputConstants.Type.MOUSE)
                ((MouseHandlerAccessor)client.mouseHandler).launchpadsTest$onButton(window, new MouseButtonInfo(key.getValue(), 0), action);
            else{
                int scancode = GLFW.glfwGetKeyScancode(key.getValue());
                ((KeyboardHandlerAccessor)client.keyboardHandler).launchpadsTest$keyPress(window, action, new KeyEvent(key.getValue(), scancode, 0));
            }
        });
    }
}
