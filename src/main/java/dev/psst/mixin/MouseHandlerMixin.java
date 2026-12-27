package dev.psst.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.psst.ui.TabListScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.9 {
/*import net.minecraft.client.input.MouseButtonInfo;
*///?}

/** While Tab shows the player list: the wheel scrolls it, a click opens it as a screen to browse. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    //? if <1.21.9 {
    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void psst$tabListClick(long window, int button, int action, int mods, CallbackInfo ci) {
    //?} else {
    /*@Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void psst$tabListClick(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
    *///?}
        if (window == psst$window() && action == InputConstants.PRESS && TabListScreen.clicked()) ci.cancel();
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void psst$tabListScroll(long window, double dx, double dy, CallbackInfo ci) {
        if (window == psst$window() && dy != 0 && TabListScreen.wheel(dy)) ci.cancel();
    }

    private static long psst$window() {
        //? if <1.21.9 {
        return Minecraft.getInstance().getWindow().getWindow();
        //?} else {
        /*return Minecraft.getInstance().getWindow().handle();
        *///?}
    }
}
