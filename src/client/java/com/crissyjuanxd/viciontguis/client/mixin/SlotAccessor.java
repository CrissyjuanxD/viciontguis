package com.crissyjuanxd.viciontguis.client.mixin;

import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Slot.class)
public interface SlotAccessor {
    @Mutable
    @Accessor("x")
    void viciontguis$x(int x);

    @Mutable
    @Accessor("y")
    void viciontguis$y(int y);
}
