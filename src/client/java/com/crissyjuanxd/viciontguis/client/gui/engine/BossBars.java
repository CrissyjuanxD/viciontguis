package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.crissyjuanxd.viciontguis.client.mixin.BossBarHudAccessor;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;

import java.util.Collection;
import java.util.List;

/** Las barras de jefe normales, las de cualquier plugin, como variables: así se rediseñan sin tocar ese plugin. */
final class BossBars {
    private BossBars() {}

    private static Collection<ClientBossBar> all() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.inGameHud == null ? List.of() : ((BossBarHudAccessor) client.inGameHud.getBossBarHud()).viciontguis$bars().values();
    }

    static ClientBossBar first() {
        for (ClientBossBar b : all()) return b;
        return null;
    }

    /** El nombre con sus colores y su letra. */
    static String name(ClientBossBar b) {
        Text name = b.getName();
        JsonElement json = TextCodecs.CODEC.encodeStart(JsonOps.INSTANCE, name).result().orElse(null);
        if (json == null || json.isJsonPrimitive()) return name.getString();
        if (json.isJsonArray()) return json.toString();
        JsonArray list = new JsonArray();
        list.add(json);
        return list.toString();
    }

    static String percent(BossBar b) { return String.valueOf(Math.round(b.getPercent() * 1000f) / 1000f); }

    static String color(BossBar b) {
        return switch (b.getColor()) {
            case PINK -> "#F06EC8";
            case BLUE -> "#3FB6F2";
            case RED -> "#F0453A";
            case GREEN -> "#4FD65A";
            case YELLOW -> "#F2D53C";
            case PURPLE -> "#9A4DF0";
            case WHITE -> "#FFFFFF";
        };
    }

    private static int parts(BossBar b) {
        return switch (b.getStyle()) {
            case PROGRESS -> 0;
            case NOTCHED_6 -> 6;
            case NOTCHED_10 -> 10;
            case NOTCHED_12 -> 12;
            case NOTCHED_20 -> 20;
        };
    }

    /** Una lista para el objeto de puestos: cada barra es una fila con {nombre}, {vida}, {color}, {tono} y {partes}. */
    static String list() {
        JsonArray out = new JsonArray();
        for (ClientBossBar b : all()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", b.getUuid().toString());
            o.addProperty("nombre", name(b));
            o.addProperty("vida", percent(b));
            o.addProperty("color", color(b));
            o.addProperty("tono", b.getColor().getName());
            o.addProperty("partes", String.valueOf(parts(b)));
            out.add(o);
        }
        return out.toString();
    }
}
