package com.supermartijn642.launchpads.test.mixin;

import com.mojang.blaze3d.platform.Window;
import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import com.supermartijn642.launchpads.test.client.TestWindow;
import org.lwjgl.sdl.SDLVideo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the window of client game tests hidden, unless they're run with '-PshowClient', and lets the tests decide its size.
 */
@Mixin(Window.class)
public class WindowMixin implements TestWindow {

    @Shadow
    private int windowedWidth;
    @Shadow
    private int windowedHeight;
    @Shadow
    private int width;
    @Shadow
    private int height;
    @Shadow
    private int framebufferWidth;
    @Shadow
    private int framebufferHeight;

    /**
     * The window is created hidden and only shown once the game has set it up.
     */
    @Redirect(
        method = "show",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_ShowWindow(J)Z")
    )
    private boolean hideWindow(long window){
        return Boolean.getBoolean("launchpads.hideWindow") || SDLVideo.SDL_ShowWindow(window);
    }

    /**
     * The size and focus the system reports would undo those of the test.
     */
    @Inject(method = {"onFocus", "onIconified", "onResize", "onFramebufferResize"}, at = @At("HEAD"), cancellable = true)
    private void ignoreSystemEvents(CallbackInfo ci){
        if(ClientTestRunner.isEnabled())
            ci.cancel();
    }

    @Override
    public void launchpadsTest$resize(int width, int height){
        this.windowedWidth = this.width = this.framebufferWidth = width;
        this.windowedHeight = this.height = this.framebufferHeight = height;
    }
}
