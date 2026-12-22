package com.supermartijn642.launchpads.test.mixin;

import com.mojang.blaze3d.platform.Window;
import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import com.supermartijn642.launchpads.test.client.TestWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the window of client game tests hidden, unless they're run with '-PshowClient', and lets the tests decide its size.
 */
@Mixin(Window.class)
public class WindowMixin implements TestWindow {

    private static final long SDL_WINDOW_HIDDEN = 0x8;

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

    @ModifyArg(
        method = "createWindowStatic",
        at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"),
        index = 3
    )
    private static long hideWindow(long flags){
        return Boolean.getBoolean("launchpads.hideWindow") ? flags | SDL_WINDOW_HIDDEN : flags;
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
