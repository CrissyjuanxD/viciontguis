package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.gui.ContainerGuiScreen;
import com.crissyjuanxd.viciontguis.client.gui.OverlayManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** En los inventarios, las guis de encima van antes del item que lleva el cursor. */
@Mixin(HandledScreen.class)
public class HandledScreenFrontMixin {
    @Inject(method = "renderCursorStack", at = @At("HEAD"))
    private void viciontguis$front(DrawContext context, int mouseX, int mouseY, CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        if (!(screen instanceof ContainerGuiScreen)) OverlayManager.renderFront(screen, context, mouseX, mouseY);
    }
}
