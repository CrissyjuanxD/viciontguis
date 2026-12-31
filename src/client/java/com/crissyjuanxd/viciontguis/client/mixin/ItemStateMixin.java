package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.gui.engine.ItemAlpha;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Guarda en cada item dibujado la transparencia que tenía la gui en ese momento. */
@Mixin(ItemGuiElementRenderState.class)
public class ItemStateMixin implements ItemAlpha.Holder {
    @Unique private float viciontguis$alpha = 1f;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void viciontguis$remember(CallbackInfo ci) {
        viciontguis$alpha = ItemAlpha.current;
    }

    @Override
    public float viciontguis$alpha() { return viciontguis$alpha; }
}
