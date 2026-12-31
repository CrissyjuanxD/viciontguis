package com.crissyjuanxd.viciontguis.client.editor;

import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Todos los sonidos del juego y del texture pack, para oírlos antes de elegir. */
final class SoundPopup extends Popup {
    private static final int ROW = 13;
    private static String search = "";

    private final Consumer<String> done;
    private final List<String> all;
    private List<String> shown;
    private String filtered;
    private final String now;

    SoundPopup(String now, Consumer<String> done) {
        super("Elegir sonido", 320, 280);
        this.now = now == null ? "" : now.contains(":") ? now : "minecraft:" + now;
        this.done = done;
        all = EditorScreen.mc().getSoundManager().getKeys().stream().map(Identifier::toString)
                .sorted((a, b) -> a.startsWith("minecraft:") == b.startsWith("minecraft:") ? a.compareTo(b) : a.startsWith("minecraft:") ? 1 : -1).toList();
    }

    static void play(String sound, float pitch) {
        Identifier id = Identifier.tryParse(sound);
        var manager = EditorScreen.mc().getSoundManager();
        manager.stopSounds(null, net.minecraft.sound.SoundCategory.UI);
        if (id != null) manager.play(PositionedSoundInstance.ui(SoundEvent.of(id), pitch, 1f));
    }

    @Override
    void draw(Ui ui) {
        int top = y + 20;
        search = ui.field("son/buscar", search, x + 6, top, w - 92, 13, "Buscar...");
        if (ui.button("Sin sonido", x + w - 82, top, 76, 13)) {
            close();
            done.accept(null);
        }
        String find = search.trim().toLowerCase(Locale.ROOT);
        if (!find.equals(filtered)) {
            filtered = find;
            shown = all.stream().filter(s -> s.contains(find)).toList();
        }
        int at = ui.beginScroll("son/lista", x + 6, top + 17, w - 12, y + h - 6 - top - 17), line = at;
        for (String s : shown) {
            if (ui.visible(line, ROW)) {
                boolean on = s.equals(now), over = ui.hover(x + 6, line, w - 18, ROW);
                if (on || over) ui.fill(x + 6, line, w - 18, ROW, on ? 0xFF3C1F63 : Ui.LIGHT);
                if (ui.bare(Icon.PLAY, x + 9, line + 2, Ui.SOFT, "Escuchar")) play(s, 1f);
                ui.text(s.replace("minecraft:", ""), x + 24, line + 3, w - 90, on || over ? Ui.TEXT : 0xFFD9CBEA);
                if (over && ui.button("Elegir", x + w - 62, line, 48, 12)) {
                    close();
                    done.accept(s);
                }
                if (ui.press(x + 6, line, w - 18, ROW)) play(s, 1f);
            }
            line += ROW;
        }
        ui.endScroll("son/lista", at, line);
    }
}
