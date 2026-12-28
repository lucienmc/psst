package dev.psst.mixin;

import dev.pane.Input;
import dev.psst.chat.ChatKeys;
import dev.psst.ui.ChannelPalette;
import dev.psst.ui.ChatApp;
import dev.psst.ui.EmojiMenus;
import dev.psst.ui.UserCards;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.9 {
/*import dev.pane.compat.Events;
import net.minecraft.client.input.CharacterEvent;
*///?}

/** The chat tab shortcuts' characters, dropped before the chat screen or any other mod sees them. */
@Mixin(value = KeyboardHandler.class, priority = 100)
public abstract class KeyboardHandlerMixin {
    //? if <1.21.9 {
    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void psst$tabShortcutChar(long window, int codePoint, int mods, CallbackInfo ci) {
        long ours = Minecraft.getInstance().getWindow().getWindow();
    //?} else {
    /*@Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void psst$tabShortcutChar(long window, CharacterEvent event, CallbackInfo ci) {
        int codePoint = event.codepoint(), mods = Events.INSTANCE.mods(event);
        long ours = Minecraft.getInstance().getWindow().handle();
    *///?}
        if (window == ours && Input.INSTANCE.screen() instanceof ChatScreen
                && (ChatKeys.swallow(codePoint, mods) || ChannelPalette.charTyped(codePoint, mods) || EmojiMenus.charTyped(codePoint, mods) || ChatApp.searchChar(codePoint, mods) || UserCards.charTyped(codePoint, mods))) {
            ci.cancel();
        }
    }
}
