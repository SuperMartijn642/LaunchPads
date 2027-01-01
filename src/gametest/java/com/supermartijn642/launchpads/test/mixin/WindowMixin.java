package com.supermartijn642.launchpads.test.mixin;

import com.mojang.blaze3d.platform.Window;
import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import com.supermartijn642.launchpads.test.client.TestWindow;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets client game tests decide the size of the window, and keeps it hidden, unless they're run with '-PshowClient'.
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
     * The game never shows its window itself, it's visible from the start unless the hint says otherwise. NeoForge creates it
     * within 'setupMinecraftWindow'.
     */
    @Inject(
        method = "<init>",
        at = @At(value = "INVOKE", target = "Lnet/neoforged/fml/loading/ImmediateWindowHandler;setupMinecraftWindow(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/Supplier;Ljava/util/function/LongSupplier;)J", remap = false)
    )
    private void hideWindow(CallbackInfo callback){
        if(Boolean.getBoolean("launchpads.hideWindow"))
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
    }

    /**
     * The size and focus the system reports would undo those of the test.
     */
    @Inject(method = {"onFocus", "onIconify", "onResize", "onFramebufferResize"}, at = @At("HEAD"), cancellable = true)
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
