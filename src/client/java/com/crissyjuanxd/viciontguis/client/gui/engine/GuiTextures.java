package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.crissyjuanxd.viciontguis.client.mixin.DrawContextInvoker;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.resource.metadata.AnimationFrameResourceMetadata;
import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dibuja texturas de gui. Si el PNG tiene su .mcmeta con "animation", se anima con el mismo formato
 * que los items y bloques: frametime, frames, interpolate, width y height.
 */
public final class GuiTextures {
    /** Suma luz en vez de tapar: para los brillos. */
    private static final RenderPipeline GLOW = RenderPipeline.builder()
            .withLocation(Identifier.of("viciontguis", "pipeline/brillo"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
            .build();
    private static final int TICK_MS = 50;
    private static final Map<Identifier, Info> CACHE = new HashMap<>();

    private static RenderPipeline pipeline = RenderPipelines.GUI_TEXTURED;

    private GuiTextures() {}

    /** Dibuja sumando luz lo que haga task. */
    public static void glowing(Runnable task) {
        pipeline = GLOW;
        try {
            task.run();
        } finally {
            pipeline = RenderPipelines.GUI_TEXTURED;
        }
    }

    /** Lo que se sabe de un PNG sin tener que abrirlo entero. */
    public static final class Info {
        public final boolean exists;
        public final int width, height, frameWidth, frameHeight;
        final int[] frames, ends;
        final boolean smooth;

        Info(boolean exists, int width, int height, int frameWidth, int frameHeight, int[] frames, int[] ends, boolean smooth) {
            this.exists = exists;
            this.width = width;
            this.height = height;
            this.frameWidth = frameWidth;
            this.frameHeight = frameHeight;
            this.frames = frames;
            this.ends = ends;
            this.smooth = smooth;
        }

        public boolean animated() { return frames != null; }

        public int frameCount() { return frames == null ? 1 : frames.length; }

        public long lengthMs() { return frames == null ? 0 : (long) ends[ends.length - 1] * TICK_MS; }
    }

    public static void clear() { CACHE.clear(); }

    public static Info info(Identifier id) {
        Info i = CACHE.get(id);
        if (i == null) CACHE.put(id, i = read(id));
        return i;
    }

    private static Info read(Identifier id) {
        Resource resource = MinecraftClient.getInstance().getResourceManager().getResource(id).orElse(null);
        if (resource == null) return new Info(false, 16, 16, 16, 16, null, null, false);
        int w = 16, h = 16;
        // El tamaño está en los bytes 16 a 24 de todo PNG
        try (InputStream in = resource.getInputStream()) {
            byte[] head = in.readNBytes(24);
            if (head.length == 24) {
                w = Math.max(1, integer(head, 16));
                h = Math.max(1, integer(head, 20));
            }
        } catch (Exception ignored) {
        }
        try {
            AnimationResourceMetadata meta = resource.getMetadata().decode(AnimationResourceMetadata.SERIALIZER).orElse(null);
            if (meta != null) {
                int fw = Math.min(w, meta.getSize(w, h).width()), fh = Math.min(h, meta.getSize(w, h).height());
                int columns = Math.max(1, w / fw), count = columns * Math.max(1, h / fh);
                List<AnimationFrameResourceMetadata> list = new ArrayList<>();
                for (AnimationFrameResourceMetadata f : meta.frames().orElse(List.of())) if (f.index() < count) list.add(f);
                if (list.isEmpty()) for (int i = 0; i < count; i++) list.add(new AnimationFrameResourceMetadata(i));
                if (list.size() > 1) {
                    int[] frames = new int[list.size()], ends = new int[list.size()];
                    int time = 0;
                    for (int i = 0; i < frames.length; i++) {
                        frames[i] = list.get(i).index();
                        ends[i] = time += Math.max(1, list.get(i).getTime(meta.defaultFrameTime()));
                    }
                    return new Info(true, w, h, fw, fh, frames, ends, meta.interpolate());
                }
                return new Info(true, w, h, fw, fh, null, null, false);
            }
        } catch (Exception e) {
            System.err.println("ViciontGuis: animación mal escrita en " + id + ".mcmeta: " + e.getMessage());
        }
        return new Info(true, w, h, w, h, null, null, false);
    }

    private static int integer(byte[] b, int at) {
        return (b[at] & 0xFF) << 24 | (b[at + 1] & 0xFF) << 16 | (b[at + 2] & 0xFF) << 8 | b[at + 3] & 0xFF;
    }

    public static void draw(DrawContext c, Identifier id, float x, float y, float w, float h, int color) {
        draw(c, id, x, y, w, h, 0f, 0f, 1f, 1f, color, -1L, true);
    }

    /**
     * Las coordenadas u y v van de 0 a 1 dentro de un cuadro de la animación.
     * startedAt: momento en que empieza la animación, o -1 para que siga el reloj general.
     */
    public static void draw(DrawContext c, Identifier id, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int color, long startedAt, boolean loop) {
        if (id == null || w <= 0f || h <= 0f || color >>> 24 == 0) return;
        Info i = info(id);
        if (!i.animated()) {
            float fu = (float) i.frameWidth / i.width, fv = (float) i.frameHeight / i.height;
            quad(c, id, x, y, w, h, u1 * fu, v1 * fv, u2 * fu, v2 * fv, color);
            return;
        }
        int total = i.ends[i.ends.length - 1];
        double ticks = (startedAt < 0 ? Util.getMeasuringTimeMs() : Util.getMeasuringTimeMs() - startedAt) / (double) TICK_MS;
        if (!loop && ticks >= total) ticks = total - 0.001;
        ticks %= total;
        int n = 0;
        while (i.ends[n] <= ticks) n++;
        frame(c, id, i, i.frames[n], x, y, w, h, u1, v1, u2, v2, color);
        if (i.smooth) {
            int from = n == 0 ? 0 : i.ends[n - 1];
            float part = (float) ((ticks - from) / (i.ends[n] - from));
            int next = i.frames[(n + 1) % i.frames.length];
            if (next != i.frames[n] && (loop || n + 1 < i.frames.length)) frame(c, id, i, next, x, y, w, h, u1, v1, u2, v2, Colors.fade(color, part));
        }
    }

    private static void frame(DrawContext c, Identifier id, Info i, int index, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int color) {
        int columns = Math.max(1, i.width / i.frameWidth);
        float fu = (float) i.frameWidth / i.width, fv = (float) i.frameHeight / i.height;
        float u = index % columns * fu, v = index / columns * fv;
        quad(c, id, x, y, w, h, u + u1 * fu, v + v1 * fv, u + u2 * fu, v + v2 * fv, color);
    }

    private static void quad(DrawContext c, Identifier id, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int color) {
        int ix = (int) x, iy = (int) y, iw = (int) w, ih = (int) h;
        if (ix == x && iy == y && iw == w && ih == h) {
            ((DrawContextInvoker) c).viciontguis$quad(pipeline, id, ix, ix + iw, iy, iy + ih, u1, u2, v1, v2, color);
            return;
        }
        // Las medidas con decimales se consiguen con la matriz, que el juego solo acepta enteros
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(w, h);
        ((DrawContextInvoker) c).viciontguis$quad(pipeline, id, 0, 1, 0, 1, u1, u2, v1, v2, color);
        c.getMatrices().popMatrix();
    }

    /** Las esquinas no se deforman: para paneles y botones de cualquier tamaño. border en píxeles de la textura. */
    public static void nineSlice(DrawContext c, Identifier id, float x, float y, float w, float h, int border, float borderScale, int color, long startedAt) {
        Info i = info(id);
        float bu = Math.min(0.5f, (float) border / i.frameWidth), bv = Math.min(0.5f, (float) border / i.frameHeight);
        float bw = Math.min(w / 2f, border * borderScale), bh = Math.min(h / 2f, border * borderScale);
        float[] xs = {x, x + bw, x + w - bw, x + w}, ys = {y, y + bh, y + h - bh, y + h};
        float[] us = {0f, bu, 1f - bu, 1f}, vs = {0f, bv, 1f - bv, 1f};
        for (int r = 0; r < 3; r++)
            for (int k = 0; k < 3; k++)
                draw(c, id, xs[k], ys[r], xs[k + 1] - xs[k], ys[r + 1] - ys[r], us[k], vs[r], us[k + 1], vs[r + 1], color, startedAt, true);
    }
}
