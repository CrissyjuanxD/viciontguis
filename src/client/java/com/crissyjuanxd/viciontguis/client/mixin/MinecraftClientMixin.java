package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.gui.ContainerGuiScreen;
import com.crissyjuanxd.viciontguis.client.gui.GameScreens;
import com.crissyjuanxd.viciontguis.client.gui.OverlayManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Cambia una pantalla del juego por el diseño que la reemplaza, si hay alguno. */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen viciontguis$replace(Screen screen) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (client.player == null || !(screen instanceof HandledScreen<?> handled) || screen instanceof ContainerGuiScreen || OverlayManager.paused) return screen;
        var keys = GameScreens.keys(screen);
        if (keys.stream().noneMatch(GameScreens.REPLACEABLE::contains)) return screen;
        var layout = OverlayManager.replacement(screen);
        if (layout == null) return screen;
        return new ContainerGuiScreen(handled.getScreenHandler(), client.player.getInventory(), screen.getTitle(), layout.getKey(), layout.getValue(), keys);
    }
}
