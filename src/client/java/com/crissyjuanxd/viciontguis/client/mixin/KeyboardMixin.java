package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.gui.GuiKeys;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Las teclas que eligió el server para abrir guis. */
@Mixin(Keyboard.class)
public class KeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void viciontguis$key(long window, int action, KeyInput input, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (action != GLFW.GLFW_PRESS || window != client.getWindow().getHandle() || client.currentScreen != null || client.player == null) return;
        if (GuiKeys.press(input)) ci.cancel();
    }
}
