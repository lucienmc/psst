package dev.psst.mixin;

import dev.psst.chat.Whispers;
import net.minecraft.network.chat.ChatTypeDecoration;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A chat type's line as it is put together, before any chat has it: whispers without their gray italic. */
@Mixin(ChatTypeDecoration.class)
public abstract class ChatTypeDecorationMixin {
    @Inject(method = "decorate", at = @At("RETURN"), cancellable = true)
    private void psst$readableWhisper(CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(Whispers.readable(cir.getReturnValue()));
    }
}
