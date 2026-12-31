package com.crissyjuanxd.viciontguis.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.UUID;

public final class EntityRenderHandler {

    /**
     * Desplazamiento vertical que usa vanilla al dibujar al jugador en el
     * inventario (InventoryScreen#drawBackground).
     */
    private static final float ENTITY_Y_OFFSET = 0.0625f;

    private EntityRenderHandler() {}

    public static LivingEntity getOrCreateEntity(GuiElement element, MinecraftClient client) {
        if (element.entityInitAttempted) return element.cachedEntity;
        element.entityInitAttempted = true;

        if (element.entityId == null || client.world == null) return null;

        try {
            EntityType<?> entityType = Registries.ENTITY_TYPE.get(Identifier.of(element.entityId));
            Entity entity = entityType.create(client.world, net.minecraft.entity.SpawnReason.COMMAND);
            if (entity instanceof LivingEntity le) {
                element.cachedEntity = le;
                le.setUuid(UUID.randomUUID());
                if (client.player != null) {
                    le.setPosition(client.player.getX(), client.player.getY(), client.player.getZ());
                } else {
                    le.setPosition(0, client.world.getSeaLevel(), 0);
                }

                if (element.entityName != null && !element.entityName.isEmpty()) {
                    le.setCustomName(Text.literal(element.entityName));
                    le.setCustomNameVisible(false);
                }
            }
        } catch (Exception e) {
            System.err.println("Error al instanciar la entidad para la GUI: " + element.entityId);
        }
        return element.cachedEntity;
    }

    public static void render(DrawContext context, GuiElement e, GuiElementRenderer.Brush b) {
        MinecraftClient client = MinecraftClient.getInstance();
        LivingEntity entity = e.type.equals("player") ? player(e, client) : getOrCreateEntity(e, client);
        if (entity == null || b.alpha < 0.05f) return;
        if (entity != client.player && client.world != null && !e.type.equals("player")) entity.age = (int) client.world.getTime();

        // La entidad se dibuja en coordenadas de pantalla, así que se pasa el recuadro por la matriz
        Vector2f a = context.getMatrices().transformPosition(e.rx + 2, e.ry + 2, new Vector2f());
        Vector2f z = context.getMatrices().transformPosition(e.rx + e.rw - 2, e.ry + e.rh - 4, new Vector2f());
        int x1 = (int) Math.min(a.x, z.x), y1 = (int) Math.min(a.y, z.y), x2 = (int) Math.max(a.x, z.x), y2 = (int) Math.max(a.y, z.y);
        // Sin area no hay nada que dibujar (p. ej. al final de la animacion de cierre).
        if (x2 <= x1 || y2 <= y1) return;
        float scale = (z.x - a.x) / Math.max(1f, e.rw - 4);
        int size = (int) (e.entityScale * Math.abs(scale));
        if (size <= 0) return;

        float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
        if (e.entityFollow && b.mouseX >= 0) {
            mx = b.mouseX;
            my = b.mouseY;
        }
        context.getMatrices().pushMatrix();
        context.getMatrices().identity();
        context.enableScissor(x1, y1, x2, y2);
        draw(context, x1, y1, x2, y2, size, mx, my, e.entityTurn + e.entitySpin * (b.now % 3_600_000L) / 1000f, entity, client);
        context.disableScissor();
        context.getMatrices().popMatrix();
    }

    private static LivingEntity player(GuiElement e, MinecraftClient client) {
        if (e.player == null || e.player.isBlank() || client.world == null) return client.player;
        for (var p : client.world.getPlayers()) if (p.getName().getString().equalsIgnoreCase(e.player.trim())) return p;
        return client.player;
    }

    /** Como InventoryScreen#drawEntity, pero además puede girar. */
    private static void draw(DrawContext context, int x1, int y1, int x2, int y2, int size, float mouseX, float mouseY, float turn, LivingEntity entity, MinecraftClient client) {
        float h = (float) Math.atan(((x1 + x2) / 2f - mouseX) / 40f), i = (float) Math.atan(((y1 + y2) / 2f - mouseY) / 40f);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI), tilt = new Quaternionf().rotateX(i * 20f * ((float) Math.PI / 180f));
        rotation.mul(tilt);
        EntityRenderState state = client.getEntityRenderDispatcher().getRenderer(entity).getAndUpdateRenderState(entity, 1f);
        state.light = 0xF000F0;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyYaw = 180f + h * 20f + turn;
            living.relativeHeadYaw = h * 20f;
            living.pitch = living.pose != EntityPose.GLIDING ? -i * 20f : 0f;
            living.width /= living.baseScale;
            living.height /= living.baseScale;
            living.baseScale = 1f;
        }
        context.addEntity(state, size, new Vector3f(0f, state.height / 2f + ENTITY_Y_OFFSET, 0f), rotation, tilt, x1, y1, x2, y2);
    }
}
