package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.gui.engine.ItemAlpha;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** El juego no deja dibujar items transparentes en las guis: aquí se les pone su transparencia. */
@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
    @ModifyArg(method = "prepareItem", require = 0, index = 11, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/state/TexturedQuadGuiElementRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/ScreenRect;Lnet/minecraft/client/gui/ScreenRect;)V"))
    private int viciontguis$alpha(int color, @Local(argsOnly = true) ItemGuiElementRenderState state) {
        float alpha = ((ItemAlpha.Holder) (Object) state).viciontguis$alpha();
        if (alpha >= 1f) return color;
        // La textura ya viene multiplicada por su alfa, así que se bajan los cuatro canales
        int a = Math.round(255 * Math.max(0f, alpha));
        return a << 24 | a << 16 | a << 8 | a;
    }
}
