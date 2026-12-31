package com.crissyjuanxd.viciontguis.client.network;

import com.crissyjuanxd.viciontguis.client.gui.DynamicGuiScreen;
import com.crissyjuanxd.viciontguis.client.gui.GuiView;
import com.crissyjuanxd.viciontguis.client.gui.OverlayManager;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;

public final class GuiNetworkHandler {

    private static String currentOpenGuiId = null;

    private GuiNetworkHandler() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(GuiPayload.ID, GuiPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(GuiActionPayload.ID, GuiActionPayload.CODEC);

        ClientPlayNetworking.registerGlobalReceiver(GuiPayload.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            client.execute(() -> handle(payload, client));
        });
        SyncNetwork.register();
    }

    private static void handle(GuiPayload payload, MinecraftClient client) {
        switch (payload.action()) {
            case OPEN, UPDATE -> {
                GuiView view;
                try {
                    view = new GuiView(payload.guiId(), JsonParser.parseString(payload.json()).getAsJsonObject());
                } catch (RuntimeException e) {
                    System.err.println("ViciontGuis: no se pudo leer la gui '" + payload.guiId() + "': " + e);
                    return;
                }
                if (!view.target.equals("screen")) {
                    OverlayManager.add(view);
                } else if (payload.action() == GuiPayload.Action.UPDATE
                        && payload.guiId().equals(currentOpenGuiId)
                        && client.currentScreen instanceof DynamicGuiScreen currentScreen) {
                    currentScreen.update(view);
                } else {
                    if (client.currentScreen instanceof DynamicGuiScreen before && before.view().id.equals(view.id)) before.silence();
                    client.setScreen(new DynamicGuiScreen(view));
                    currentOpenGuiId = payload.guiId();
                }
            }
            case CLOSE, DELETE -> {
                if (!OverlayManager.removeOverlay(payload.guiId())) {
                    if (payload.guiId().equals(currentOpenGuiId) && client.currentScreen instanceof DynamicGuiScreen screen) {
                        screen.close();
                        currentOpenGuiId = null;
                    }
                }
            }
        }
    }

    /** El jugador dejó de ver una gui: el plugin se entera para poder avisar a quien la abrió. */
    public static void closed(String guiId) {
        if (guiId.equals(currentOpenGuiId)) currentOpenGuiId = null;
        JsonObject o = new JsonObject();
        o.addProperty("gui", guiId);
        SyncNetwork.send("closed", o);
    }

    public static void sendAction(String action) {
        sendAction(currentOpenGuiId, action);
    }

    public static void sendAction(String guiId, String action) {
        if (ClientPlayNetworking.canSend(GuiActionPayload.ID)) {
            String safeGuiId = guiId != null ? guiId : "none";
            ClientPlayNetworking.send(new GuiActionPayload(safeGuiId, action));
        }
    }

    public static void simulatePayload(String id, String actionStr, String json) {
        handle(new GuiPayload(GuiPayload.Action.valueOf(actionStr), id, json), MinecraftClient.getInstance());
    }
}
