package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.gui.OverlayManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Las guis de encima, en las pantallas que no son inventarios. */
@Mixin(Screen.class)
public class ScreenFrontMixin {
    @Inject(method = "renderWithTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawDeferredElements()V"))
    private void viciontguis$front(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        OverlayManager.renderFront((Screen) (Object) this, context, mouseX, mouseY);
    }
}
