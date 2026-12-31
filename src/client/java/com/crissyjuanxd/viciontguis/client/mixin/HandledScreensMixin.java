package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.gui.ContainerGuiScreen;
import com.crissyjuanxd.viciontguis.client.gui.OverlayManager;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Un inventario cuyo título es "viciontguis.gui.algo" se abre con el diseño "algo" que mandó el plugin. */
@Mixin(HandledScreens.class)
public class HandledScreensMixin {
    private static final String VICIONTGUIS$TITLE = "viciontguis.gui.";

    @Inject(method = "open", at = @At("HEAD"), cancellable = true)
    private static void viciontguis$open(ScreenHandlerType<?> type, MinecraftClient client, int id, Text title, CallbackInfo ci) {
        if (client.player == null || !(title.getContent() instanceof TranslatableTextContent t) || !t.getKey().startsWith(VICIONTGUIS$TITLE)) return;
        String gui = t.getKey().substring(VICIONTGUIS$TITLE.length());
        JsonObject layout = OverlayManager.layout(gui);
        if (layout == null) return;
        ScreenHandler handler = type.create(id, client.player.getInventory());
        client.player.currentScreenHandler = handler;
        client.setScreen(new ContainerGuiScreen(handler, client.player.getInventory(), title, gui, layout, List.of("custom", "containers")));
        ci.cancel();
    }
}
