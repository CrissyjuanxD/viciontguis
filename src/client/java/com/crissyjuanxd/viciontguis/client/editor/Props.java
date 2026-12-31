package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GameScreens;
import com.crissyjuanxd.viciontguis.client.gui.GuiView;
import com.crissyjuanxd.viciontguis.client.gui.HudParts;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTextures;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Qué se puede cambiar de lo que está elegido: un objeto, varios, un grupo o la gui entera. */
final class Props {
    private static final Map<String, String> BARS = Fields.map("left_to_right", "Hacia la derecha", "right_to_left", "Hacia la izquierda", "bottom_to_top", "Hacia arriba", "top_to_bottom", "Hacia abajo", "center_horizontal", "Desde el centro, a los lados", "center_vertical", "Desde el centro, arriba y abajo");
    private static final Map<String, String> ALIGN = Fields.map("left", "Izquierda", "center", "Centro", "right", "Derecha");

    private Props() {}

    static void draw(DesignScreen s, Ui ui, int x, int top, int w) {
        Doc doc = s.doc;
        if (doc.group != null && doc.groupJson(doc.group) != null) group(s, new Fields(s, ui, x, top, w, List.of(doc.groupJson(doc.group)), "g" + doc.group));
        else if (!doc.selected.isEmpty()) {
            StringBuilder ids = new StringBuilder();
            for (JsonObject e : doc.selected) ids.append(Doc.id(e)).append(',');
            elements(s, new Fields(s, ui, x, top, w, List.copyOf(doc.selected), "e" + ids));
        } else gui(s, new Fields(s, ui, x, top, w, List.of(doc.gui), "gui"));
    }

    // ---- La gui entera ----

    private static void gui(DesignScreen s, Fields f) {
        Doc doc = s.doc;
        if (doc.row()) {
            f.note("Esta es la fila de la lista. Lo que pongas aquí sale en cada puesto. Usa {puesto}, {nombre}, {valor} o lo que traiga cada fila.");
            s.bottom = f.y;
            return;
        }
        if (doc.created() && f.section("datos", "Datos")) {
            f.targets = List.of(doc.def);
            f.text("Nombre", "name", doc.id, "Cómo sale en la lista de guis", false);
            f.text("Para qué es", "about", "", "Una nota para acordarte", false);
            f.targets = List.of(doc.gui);
            f.note("Id: " + doc.id);
        }
        String target = doc.target();
        if (f.section("sitio", "Sitio y tamaño")) {
            Map<String, String> modes = new LinkedHashMap<>();
            for (GuiView.ScaleMode m : GuiView.ScaleMode.values()) modes.put(m.key, m.label);
            f.choice("Tamaño", "scale_mode", modes, doc.menu() || Json.flag(doc.gui, "fixed_scale", false) ? "fixed" : "game", "Cómo se adapta a la pantalla y a la escala de GUI de cada jugador");
            f.slider("Escala", "scale", 0.25f, 3f, 1f, "Agranda o achica todo a la vez");
            f.pair("X", "x", 0, "Y", "y", 0, "Mueve la gui entera");
            if (target.equals("over") || target.equals("inventory")) f.choice("Sigue a", "relative", Fields.map("center", "El centro de la pantalla del juego", "container", "Su esquina", "screen", "La ventana"), "center", "De dónde cuelga la gui");
            f.slider("Opacidad", "opacity", 0f, 1f, 1f, "De toda la gui");
        }
        if (target.equals("over") && f.section("encima", "Encima de")) {
            List<ListPopup.Option> screens = new ArrayList<>();
            GameScreens.LABELS.forEach((k, v) -> screens.add(new ListPopup.Option(k, v)));
            f.many("Pantallas", "screens", screens, "Elegir...", "En qué pantallas del juego sale");
            f.text("Título", "title_match", "cualquiera", "Solo en las que tengan esto en el título: así sale en un cofre concreto", false);
            f.choice("Capa", "layer", Fields.map("front", "Encima de todo", "back", "Detrás de los items"), "front", "Detrás de los items puedes cambiar el fondo de la pantalla sin taparlos");
        }
        if (doc.menu() && f.section("fondo", "Fondo")) {
            f.color("Oscurecer", "dim", "#99000000", true, "El velo sobre el juego. Con transparencia total se ve todo limpio");
            f.flag("Desenfocar el juego", "blur", !doc.container(), "El juego de atrás se ve borroso");
            f.note("El panel de una gui es un objeto más: puedes borrarlo, ponerle opacidad o cambiarle la textura.");
        }
        if (doc.container()) inventory(s, f);
        if (target.equals("hud") && f.section("hud", "En el HUD")) {
            List<ListPopup.Option> parts = new ArrayList<>();
            HudParts.LABELS.forEach((k, v) -> parts.add(new ListPopup.Option(k, v)));
            f.many("Ocultar", "hide_hud", parts, "Nada", "Partes del juego que se ocultan mientras esta gui está puesta");
            f.number("Orden", "order", 0, "Con dos HUD en el mismo sitio, el de número más alto va encima");
        }
        if (f.section("aparece", "Cómo aparece")) {
            f.anim("Al abrir", "enter", AnimPopup.Kind.ENTER);
            f.anim("Al cerrar", "exit", AnimPopup.Kind.EXIT);
            f.number("Escalera", "stagger", 0, "Milisegundos entre la entrada de un objeto y la del siguiente");
            if (!doc.menu()) {
                f.text("Se ve si", "show_if", "siempre", "Una cuenta con variables, como {vida} < 6");
                f.number("Dura (s)", "seconds", 0, "Se quita sola a los segundos que digas, contando su animación al cerrar. 0: se queda");
                f.text("Apilar en", "stack", "no se apila", "Las que lleven el mismo nombre se ponen una debajo de otra en vez de taparse", false);
            }
            f.sound("Sonido al abrir", "open_sound");
            f.sound("Sonido al cerrar", "close_sound");
        }
        if (f.section("propias", "Variables de esta gui", false)) vars(s, f);
        s.bottom = f.y;
    }

    private static void inventory(DesignScreen s, Fields f) {
        if (!f.section("inventario", "Inventario")) return;
        Doc doc = s.doc;
        if (!Json.strings(doc.gui, "replace").isEmpty()) {
            f.note("Rediseña: " + GameScreens.LABELS.getOrDefault(Json.strings(doc.gui, "replace").getFirst(), "") + ". Los slots son los de verdad, así que el juego los sigue moviendo igual.");
        } else if (doc.def != null) {
            JsonObject inv = Json.object(doc.def, "inventory");
            if (inv == null) doc.def.add("inventory", inv = new JsonObject());
            f.targets = List.of(inv);
            f.choice("Lo de dentro", "save", Fields.map("player", "Cada uno el suyo", "shared", "Uno para todos", "none", "Se pierde al cerrar"), "player", "Qué pasa con los items que se meten");
            f.targets = List.of(doc.gui);
            int own = doc.slotCount();
            f.note(own == 0 ? "Aún no tiene slots propios: ponlos con Agregar." : own > 54 ? "Tiene " + own + " slots propios, y el juego solo deja 54: los de más no salen." : "Tiene " + own + (own == 1 ? " slot propio." : " slots propios. Caben hasta 54."));
        }
        // Lo del jugador es independiente de los slots propios: se puede poner entero, a medias o nada
        boolean bag = false, bar = false;
        for (JsonObject e : doc.elements()) {
            if (!Json.string(e, "type", "").equals("slots")) continue;
            String of = Json.string(e, "inventory", "container");
            bag |= of.equals("player");
            bar |= of.equals("hotbar");
        }
        if (!bag && f.button(Icon.PLUS, "Inventario del jugador", "Los 27 slots de la mochila, sueltos: los mueves donde quieras")) s.add(Presets.slots("player", 9, 3, 0, 50));
        if (!bar && f.button(Icon.PLUS, "Barra de items", "Los 9 slots de abajo, también sueltos")) s.add(Presets.slots("hotbar", 9, 1, 0, 88));
        if (!bag || !bar) f.note("Sin esos slots el jugador no ve su inventario en esta gui.");
    }

    private static void vars(DesignScreen s, Fields f) {
        JsonObject own = Json.object(s.doc.gui, "vars");
        f.note("Solo existen dentro de esta gui: sirven para pestañas, interruptores o contadores.");
        if (own != null) for (String name : List.copyOf(own.keySet())) {
            String now = Json.string(own, name, "");
            Ui ui = f.ui;
            ui.text(name, f.x + 1, f.y + 4, 58, Ui.SOFT);
            String typed = ui.field("var/" + name, now, f.x + 68, f.y, f.w - 82, 14, "vacía");
            if (!typed.equals(now)) s.doc.edit("var/" + name, () -> own.addProperty(name, typed));
            if (ui.bare(Icon.TRASH, f.x + f.w - 11, f.y + 3, Ui.FAINT, "Quitar")) s.doc.edit(null, () -> own.remove(name));
            f.y += Fields.ROW;
        }
        Ui ui = f.ui;
        s.newVar = ui.field("var+", s.newVar, f.x, f.y, f.w - 52, 14, "nombre nuevo");
        String clean = s.newVar.trim().replaceAll("[^A-Za-z0-9_.\\-]", "_");
        if (ui.button(null, "Agregar", f.x + f.w - 50, f.y, 49, 14, false, null, !clean.isEmpty())) {
            s.doc.edit(null, () -> {
                JsonObject o = Json.object(s.doc.gui, "vars");
                if (o == null) s.doc.gui.add("vars", o = new JsonObject());
                if (!o.has(clean)) o.addProperty(clean, "");
            });
            s.newVar = "";
        }
        f.y += Fields.ROW;
    }

    // ---- Un grupo ----

    private static void group(DesignScreen s, Fields f) {
        Doc doc = s.doc;
        s.align(f);
        String now = doc.group, typed = f.ui.field("grupo/id", now, f.x, f.y, f.w - 1, 14, "nombre");
        if (!typed.equals(now)) s.renameGroup(typed);
        f.y += Fields.ROW + 1;
        if (f.button(Icon.UNGROUP, "Separar (" + doc.members(doc.group).size() + " objetos)", "Vuelve a dejar cada objeto suelto, donde está")) {
            doc.split();
            s.bottom = f.y;
            return;
        }
        if (f.section("sitio", "Sitio y tamaño")) {
            f.pair("X", "x", 0, "Y", "y", 0, "Cuánto se movió el grupo");
            f.slider("Escala", "scale", 0.1f, 4f, 1f, null);
            f.slider("Giro", "rotation", -180f, 180f, 0f, "En grados");
            f.slider("Opacidad", "opacity", 0f, 1f, 1f, "De todo el grupo");
            f.flag("Visible", "visible", true, null);
            inZone(s, f);
        }
        if (f.section("anim", "Animaciones")) anims(f, false);
        if (f.section("cuando", "Cuándo se ve")) f.text("Si", "show_if", "siempre", "Una cuenta con variables, como {vida} < 6");
        f.note("Doble clic en un objeto del grupo para cambiar solo ese.");
        s.bottom = f.y;
    }

    private static void anims(Fields f, boolean press) {
        f.anim("Al salir", "enter", AnimPopup.Kind.ENTER);
        f.anim("Al irse", "exit", AnimPopup.Kind.EXIT);
        f.anim("En reposo", "idle", AnimPopup.Kind.IDLE);
        f.anim("Con el cursor", "hover", AnimPopup.Kind.HOVER);
        if (press) f.anim("Al hacer clic", "press", AnimPopup.Kind.PRESS);
        f.anim("Al moverse", "move", AnimPopup.Kind.MOVE);
    }

    // ---- Objetos ----

    private static void elements(DesignScreen s, Fields f) {
        Doc doc = s.doc;
        List<JsonObject> all = f.targets;
        JsonObject e = all.getFirst();
        String type = Json.string(e, "type", "image");
        boolean same = true, one = all.size() == 1;
        for (JsonObject x : all) same &= Json.string(x, "type", "image").equals(type);

        s.align(f);
        if (one) {
            Icon.ofType(type).draw(f.ui.c, f.x + 1, f.y + 3, Ui.ACCENT);
            if (doc.base == null || doc.original(e) == null) {
                String id = Doc.id(e), typed = f.ui.field("objeto/id", s.renaming == e ? s.newId : id, f.x + 14, f.y, f.w - 15, 14, "nombre");
                s.rename(e, id, typed);
            } else f.ui.text(Doc.id(e), f.x + 15, f.y + 4, f.w - 16, Ui.TEXT);
            f.y += Fields.ROW + 1;
        } else {
            f.ui.text(all.size() + " objetos", f.x + 1, f.y + 4, f.w, Ui.TEXT);
            f.y += Fields.ROW;
            if (f.button(Icon.GROUP, "Unir en uno solo", "Quedan juntos: se mueven, crecen y se animan como un objeto. Ctrl+G")) {
                doc.join();
                s.bottom = f.y;
                return;
            }
        }
        if (one && doc.base != null && doc.original(e) != null) like(s, f, e);

        boolean words = same && (type.equals("text") || type.equals("rich_text")), fixed = same && (type.equals("slots") || type.equals("ranking"));
        if (f.section("sitio", "Sitio y tamaño")) {
            f.pair("X", "x", 0, "Y", "y", 0, "Un número, un porcentaje como 50% o una cuenta como {vida} * 4");
            if (same && !words && !fixed) f.pair("Ancho", "width", size(type), "Alto", "height", size(type), "Ancho y alto. También vale un porcentaje de la pantalla");
            f.corners("Cuelga de", "anchor", "center", "De qué parte de la pantalla cuelga. En una esquina, se queda ahí en cualquier tamaño de ventana");
            if (!words && !fixed) f.corners("Crece desde", "pivot", "center", "El punto que se queda quieto al cambiar de tamaño, girar o crecer");
            if (!words) f.slider("Escala", "scale", 0.1f, 4f, 1f, null);
            f.slider("Giro", "rotation", -180f, 180f, 0f, "En grados");
            f.slider("Opacidad", "opacity", 0f, 1f, 1f, null);
            Map<String, String> modes = new LinkedHashMap<>();
            modes.put("", "Igual que su gui");
            for (GuiView.ScaleMode m : GuiView.ScaleMode.values()) modes.put(m.key, m.label);
            f.choice("Adaptar", "scale_mode", modes, "", "Este objeto puede adaptarse a la pantalla distinto que los demás");
            f.flag("Visible", "visible", true, null);
            if (!type.equals("scroll")) inZone(s, f);
            if (doc.container()) f.flag("Delante de los items", "front", false, "Se dibuja encima de lo que hay en los slots");
        }
        if (same) type(s, f, type, e, one);
        if (same && type.equals("scroll")) {
            if (f.section("cuando", "Cuándo se ve")) f.text("Si", "show_if", "siempre", "Una cuenta con variables, como {vida} < 6");
            s.bottom = f.y;
            return;
        }
        if (f.section("anim", "Animaciones")) {
            anims(f, true);
            if (Json.has(e, "anim_speed")) f.number("Llegada", "anim_speed", 0, "Qué tan rápido llega cuando su plugin lo cambia de sitio");
        }
        boolean clicks = same && !fixed && !type.equals("custom_slot");
        if (clicks && f.section("clic", "Al hacer clic", type.equals("custom_button") || type.equals("invisible_button") || type.equals("item_slot"))) {
            f.steps("Clic", "on_click");
            f.steps("Clic derecho", "on_right_click");
            if (Json.has(e, "action") || doc.base != null) f.text("Avisa a su plugin", "action", "", "El nombre que recibe el plugin que hizo esta gui", false);
            f.sound("Sonido", "click_sound");
            f.number("Espera (s)", "cooldown", 0, "Segundos mínimos entre clic y clic");
            f.text("Permiso", "permission", "", "Quien no lo tenga no ve este objeto", false);
            f.flag("Desactivado", "disabled", false, "Se ve apagado y no se puede pulsar");
        }
        if (f.section("cursor", "Al pasar el cursor", false)) {
            f.lines("Texto que sale", "tooltip", 3, "Una línea por renglón. &c color, &l negrita", "El recuadro con texto, como el de los items");
            f.color("Color encima", "hover_color", null, true, null);
            if (same && !words) f.texture("Otra textura", "hover_texture", null);
            f.sound("Sonido", "hover_sound");
        }
        if (f.section("cuando", "Cuándo se ve")) f.text("Si", "show_if", "siempre", "Una cuenta con variables: {vida} < 6, {llueve} == si, {dia} >= 5 && {equipo} != rojo");
        s.bottom = f.y;
    }

    private static double size(String type) {
        return switch (type) { case "item", "head" -> 16; case "custom_slot" -> 18; default -> 0; };
    }

    private static void like(DesignScreen s, Fields f, JsonObject e) {
        String pattern = s.doc.pattern(e);
        if (pattern != null) {
            boolean on = Json.has(e, Doc.LIKE), next = f.ui.flag("Cambiar también los parecidos", on, f.x + 1, f.y + 1, f.w - 2, "Lo que cambies en este se hace en todos los que se llamen " + pattern);
            if (next != on) s.doc.edit(null, () -> { if (next) e.addProperty(Doc.LIKE, pattern); else e.remove(Doc.LIKE); });
            f.y += Fields.ROW;
        }
    }

    private static void type(DesignScreen s, Fields f, String type, JsonObject e, boolean one) {
        switch (type) {
            case "text", "rich_text" -> {
                if (!f.section("texto", "Texto")) return;
                if (type.equals("text")) f.lines("Texto", "text", 2, "Escribe aquí. &c color, &l negrita, {variable}", "Los colores van con & y una letra, o &#FF55AA. {original} es lo que puso el plugin");
                else if (one && e.get("message") != null && !e.get("message").isJsonPrimitive()) f.note("Este mensaje lo arma su plugin.");
                else f.lines("Mensaje", "message", 5, "Texto largo. &c color, &l negrita, {variable}", null);
                f.custom("Letra", look(e), "Arcoíris, degradado, pulso, letra por letra...", () -> new LookPopup(e, f::set));
                f.slider("Tamaño", "scale", 0.25f, 6f, type.equals("text") ? 1.5f : 1f, null);
                f.color("Color", "color", "#FFFFFF", true, null);
                f.choice("Alinear", "text_align", ALIGN, type.equals("text") ? "center" : "left", null);
                f.flag("Negrita", "bold", false, null);
                f.flag("Cursiva", "italic", false, null);
                f.flag("Subrayado", "underline", false, null);
                f.number("Ancho máx.", "max_width", type.equals("text") ? 0 : 300, "Más allá de esto salta de línea. 0: nunca");
                if (type.equals("rich_text")) f.number("Alto máx.", "max_height", 0, "Si no cabe, la letra se achica");
                f.number("Interlineado", "line_height", 11, null);
                f.flag("Contar al cambiar", "count", false, "Si es un número y cambia, sube o baja contando");
            }
            case "text_box" -> box(s, f, e);
            case "scroll" -> scroll(s, f, e, one);
            case "image" -> { if (f.section("imagen", "Imagen")) image(f, "texture"); }
            case "custom_button" -> { if (f.section("imagen", "Botón")) { image(f, "texture"); f.note("Para ponerle texto, agrega un objeto de texto encima y únelos."); } }
            case "rect" -> {
                if (!f.section("cuadro", "Cuadro")) return;
                f.color("Color", "color", "#FFFFFF", false, null);
                f.color("Degradado", "color2", null, true, "El color de abajo");
                f.number("Borde", "border", 0, "Grosor");
                f.color("Color del borde", "border_color", "#000000", false, null);
                f.number("Redondeo", "radius", 0, "De las esquinas");
            }
            case "progress_bar" -> bar(f, e);
            case "item", "item_slot" -> item(s, f, e, type);
            case "head" -> { if (f.section("cabeza", "Cabeza")) f.text("Jugador", "player", "quien la mira", "El nombre de un jugador conectado"); }
            case "entity", "player" -> {
                if (!f.section("entidad", "Personaje")) return;
                if (type.equals("player")) f.text("Jugador", "player", "quien la mira", "El nombre de un jugador conectado");
                else f.text("Mob", "entity_id", "minecraft:zombie", "El id del mob", false);
                f.number("Tamaño", "entity_scale", 30, null);
                f.flag("Mira al cursor", "entity_follow", true, null);
                f.number("Girado", "entity_turn", 0, "Grados");
                f.number("Da vueltas", "entity_spin", 0, "Grados por segundo");
                image(f, "texture");
            }
            case "text_input" -> {
                if (!f.section("entrada", "Donde se escribe")) return;
                f.text("Sin escribir", "placeholder", "", "Lo que se lee mientras está vacío");
                f.number("Letras máx.", "max_length", 32, "Hasta 256");
                f.flag("Solo números", "numeric", false, null);
                f.flag("Oculto", "password", false, "Se ven puntos en vez de lo escrito");
                f.choice("Estilo", "input_style", Fields.map("", "Normal", "metal", "Metal"), "", null);
                f.texture("Textura", "input_texture", null);
                f.texture("Escribiendo", "input_focus_texture", null);
                f.note("Lo escrito se usa en los pasos de un botón como {campo:" + Doc.id(e) + "}.");
            }
            case "slots" -> slots(f);
            case "custom_slot" -> {
                if (!f.section("ranura", "Ranura propia")) return;
                Map<String, String> ids = new LinkedHashMap<>();
                for (JsonObject d : EditorData.list("slots")) ids.put(Json.string(d, "id", ""), Json.string(d, "name", Json.string(d, "id", "")));
                if (ids.isEmpty()) f.note("Todavía no hay ranuras. Créalas en la pestaña Ranuras.");
                else f.choice("Ranura", "slot_id", ids, "", "Un sitio para items que el jugador lleva aparte de su inventario");
                slotLook(f);
            }
            case "ranking" -> ranking(s, f, e, one);
            default -> { }
        }
    }

    private static void box(DesignScreen s, Fields f, JsonObject e) {
        if (f.section("texto", "Texto")) {
            f.lines("Texto", "text", 4, "Escribe aquí. &c color, &l negrita, {variable}", "Cada renglón es una línea. {original} es lo que puso el plugin");
            if (f.button(Icon.PLUS, "Formatos", "Efectos en una sola parte, otra fuente, imágenes animadas, items, tamaños, alinear una línea..."))
                s.open(ListPopup.one(f.x, f.y, 270, Fields.formats(), null, k -> f.insert("text", k)));
            f.custom("Letra", look(e), "Arcoíris, degradado, pulso, letra por letra... para todo el texto", () -> new LookPopup(e, f::set));
            f.color("Color", "color", "#FFFFFF", true, null);
            f.choice("Alinear", "text_align", Fields.map("left", "Izquierda", "center", "Centro", "right", "Derecha", "justify", "Justificado"), "center", null);
            f.flag("Negrita", "bold", false, null);
            f.flag("Cursiva", "italic", false, null);
            f.number("Ancho máx.", "max_width", 0, "Más allá de esto salta de línea. 0: nunca");
            f.number("Interlineado", "line_gap", 4, "Espacio entre renglones");
        }
        if (!f.section("fondotexto", "Fondo del texto")) return;
        f.color("Color", "bg_color", null, true, "Sin color no hay fondo");
        f.color("Degradado", "color2", null, true, "El color de abajo");
        f.number("Borde", "border", 0, "Grosor");
        f.color("Color del borde", "border_color", "#000000", false, null);
        f.number("Redondeo", "radius", 0, "De las esquinas");
        f.pair("Relleno", "padding", 12, "Vertical", "padding_y", Json.number(e, "padding", 12f), "Lo que sobra entre el texto y el borde");
        f.texture("O una textura", "texture", "Cualquier imagen, también animada, en vez del color. Se estira al tamaño del texto");
        if (f.has("texture")) {
            f.color("Tinte", "tint", "#FFFFFF", true, "Tiñe la textura");
            f.number("Esquinas fijas", "slice", 0, "Píxeles del borde que no se deforman al estirarse");
        }
        f.note("Con el ancho y el alto en 0, el fondo crece solo con el texto.");
    }

    private static void scroll(DesignScreen s, Fields f, JsonObject e, boolean one) {
        if (f.section("zona", "Zona que se desplaza")) {
            f.choice("Se mueve", "direction", Fields.map("vertical", "Arriba y abajo", "horizontal", "A los lados"), "vertical", null);
            f.choice("Empieza", "start", Fields.map("start", "Por el principio", "end", "Por el final"), "start", "Por el final sirve para chats y avisos: se queda abajo cuando llega algo nuevo");
            if (!f.has("step")) f.number("Rapidez", "speed", 24, "Cuánto baja con cada vuelta de la rueda");
            f.number("De a", "step", 0, "Salta de fila en fila. Para slots pon 18. 0: suave");
            f.number("Margen final", "margin", 0, "Espacio de más al llegar al final");
            if (one) {
                String id = Doc.id(e);
                List<JsonObject> in = s.doc.inside(id);
                f.note(in.isEmpty() ? "Está vacía. Elige un objeto y en Sitio y tamaño ponlo en esta zona, o usa el botón." : "Dentro: " + (in.size() == 1 ? "1 cosa" : in.size() + " cosas") + ". Al mover la zona se mueven con ella.");
                if (f.button(Icon.PLUS, "Meter lo que hay aquí", "Todo lo que cae en la zona y lo que sigue hacia abajo, menos los paneles de fondo")) s.fillZone(e);
                if (!in.isEmpty() && f.button(Icon.UNGROUP, "Soltar todo", null)) s.doc.edit(null, () -> in.forEach(m -> m.remove("scroll_in")));
            }
        }
        if (!f.section("zonabarra", "Barra")) return;
        f.flag("Poner la barra", "bar", true, "Sin ella se sigue bajando con la rueda");
        if (!Json.flag(e, "bar", true)) return;
        boolean across = Json.string(e, "direction", "vertical").equals("horizontal");
        f.choice("Lado", "bar_side", across ? Fields.map("end", "Abajo", "start", "Arriba") : Fields.map("end", "Derecha", "start", "Izquierda"), "end", null);
        f.pair("Grosor", "bar_size", 4, "Margen", "bar_gap", 0, "Con el margen en negativo, la barra queda fuera de la zona");
        f.color("Color", "bar_color", "#C9A6FF", false, null);
        f.color("Con el cursor", "bar_hover_color", null, true, null);
        f.color("Carril", "bar_back", "#60000000", true, "Lo que hay detrás de la barra");
        f.number("Redondeo", "bar_radius", 2, null);
        f.texture("Textura", "bar_texture", "La pieza que se arrastra");
        f.texture("Del carril", "bar_back_texture", null);
        if (f.has("bar_texture") || f.has("bar_back_texture")) f.number("Esquinas fijas", "bar_slice", 0, "Píxeles del borde que no se deforman al estirarse");
        f.note("Si todo cabe en la zona, la barra no sale.");
    }

    /** En qué zona que se desplaza va lo elegido. */
    private static void inZone(DesignScreen s, Fields f) {
        Map<String, String> zones = new LinkedHashMap<>();
        zones.put("", "Ninguna");
        for (JsonObject z : s.doc.elements()) if (Json.string(z, "type", "").equals("scroll")) zones.put(Doc.id(z), Doc.id(z));
        if (zones.size() > 1 || f.has("scroll_in")) f.choice("Se desplaza en", "scroll_in", zones, "", "Lo que está en una zona se baja con la rueda y se recorta en sus bordes");
    }

    private static String look(JsonObject e) {
        List<String> effects = Json.strings(e, "effects");
        String style = Json.string(e, "style", "");
        if (effects.isEmpty() && style.isEmpty() && Json.has(e, "font")) return Json.string(e, "font", "").replace("minecraft:", "");
        return effects.isEmpty() ? style.isEmpty() ? Json.flag(e, "outline", false) ? "Con contorno" : "Normal" : LookPopup.name(style) : String.join(" + ", effects.stream().map(LookPopup::name).toList());
    }

    private static void image(Fields f, String key) {
        f.texture("Textura", key, "Si el PNG trae su .mcmeta, se anima igual que un item");
        f.color("Tinte", "tint", "#FFFFFF", true, "Tiñe la textura");
        String texture = f.get(key, null);
        Identifier id = texture == null ? null : Identifier.tryParse(texture);
        if (id != null && GuiTextures.info(id).animated()) {
            f.flag("Repetir la animación", "texture_loop", true, "Si no, se queda en el último cuadro");
            f.flag("Empezar al salir", "texture_restart", !f.targets.getFirst().has("texture_loop") || Json.flag(f.targets.getFirst(), "texture_loop", true) ? false : true, "La animación empieza cuando el objeto aparece");
        }
        f.number("Esquinas fijas", "slice", 0, "Píxeles del borde que no se deforman al cambiar de tamaño: para paneles y botones");
    }

    private static void bar(Fields f, JsonObject e) {
        boolean ring = f.get("shape", "bar").equals("ring"), plain = !f.has("progress_texture");
        if (f.section("barra", "Barra")) {
            f.text("Lleno", "progress", "0 a 1", "Una cuenta de 0 a 1: {vida} / {vida_max}, {fuel} / 100...");
            f.choice("Forma", "shape", Fields.map("bar", "Barra", "ring", "Aro"), "bar", null);
            f.choice("Se llena", "direction", ring ? Fields.map("left_to_right", "Como un reloj", "right_to_left", "Al revés") : BARS, "left_to_right", null);
            if (ring) f.number("Grosor", "ring_width", 5, null);
            f.number("Rapidez", "progress_speed", 0, "Qué tan rápido llega al valor nuevo. 0: de golpe. Entre 5 y 10 se ve suave");
        }
        if (f.section("barralook", "Aspecto de la barra")) {
            if (!ring) {
                f.texture("Vacía", "texture", null);
                f.texture("Llena", "progress_texture", "Sin textura, la barra es de color");
            }
            if (plain || ring) {
                f.color("Color", "color", "#FFFFFF", false, null);
                f.color("Degradado", "color2", null, true, null);
                if (!ring) {
                    f.number("Borde", "border", 0, null);
                    f.color("Color del borde", "border_color", "#000000", false, null);
                    f.number("Redondeo", "radius", 0, null);
                }
            } else {
                f.color("Tinte", "tint", "#FFFFFF", true, null);
                f.pair("X", "fill_x", 0, "Y", "fill_y", 0, "Dónde empieza la parte que se llena, dentro de la textura");
                f.pair("Ancho", "fill_width", Json.integer(e, "width", 0), "Alto", "fill_height", Json.integer(e, "height", 0), "Cuánto mide la parte que se llena");
            }
            f.color("Parte vacía", "empty_color", null, true, null);
            f.custom("Según lo llena", colors(e), "Cambia de color sola: por ejemplo roja cuando queda poco", () -> new ColorsPopup("Colores de vacía a llena", Json.strings(e, "value_colors"), Json.flag(e, "value_steps", false), (list, steps) -> {
                f.set("value_colors", list.isEmpty() ? null : Fields.strings(list));
                f.set("value_steps", steps ? new com.google.gson.JsonPrimitive(true) : null);
            }));
            f.number("Partes", "segments", 0, "La parte en trozos, como corazones o muescas");
            if (Json.integer(e, "segments", 0) > 1) {
                f.number("Separación", "segment_gap", 1, null);
                f.flag("Llenar de trozo en trozo", "segment_snap", false, null);
            }
            if (!ring) f.choice("Efecto", "bar_effect", Fields.map("none", "Ninguno", "shine", "Brillo que la recorre", "stripes", "Rayas que avanzan"), "none", null);
            if (f.has("bar_effect")) f.slider("Velocidad", "bar_effect_speed", 0.1f, 4f, 1f, null);
        }
        if (f.section("barrareac", "Cómo reacciona")) {
            f.color("Rastro", "ghost_color", null, true, "Lo que se acaba de perder se queda un momento con este color");
            if (f.has("ghost_color")) f.number("Dura (ms)", "ghost_delay", 450, null);
            f.anim("Al bajar", "on_down", AnimPopup.Kind.PRESS);
            f.anim("Al subir", "on_up", AnimPopup.Kind.PRESS);
            f.anim("Cuando queda poco", "low_anim", AnimPopup.Kind.IDLE);
            if (f.has("low_anim")) f.slider("Poco es", "low_at", 0f, 1f, 0.25f, "Parte de la barra desde la que empieza");
        }
        if (f.section("barraarrastra", "Que se pueda arrastrar", false)) {
            f.text("Variable", "drag_var", "", "La variable de esta gui que cambia al arrastrar. Sirve para volumen, cantidad a comprar...", false);
            if (f.has("drag_var")) {
                f.pair("De", "drag_min", 0, "A", "drag_max", 1, null);
                f.number("De a", "drag_step", 0, "Cada cuánto salta. 0: libre");
                f.note("Pon en Lleno la cuenta con esa variable. Al soltar corren los pasos de \"Al hacer clic\".");
            }
        }
    }

    private static String colors(JsonObject e) {
        int n = Json.strings(e, "value_colors").size();
        return n == 0 ? "No cambia" : n + " colores";
    }

    private static void item(DesignScreen s, Fields f, JsonObject e, String type) {
        if (!f.section("item", "Item")) return;
        f.custom("Item", itemName(e), "Del juego, de tus plugins, de tus items o de tu inventario", () -> new ItemPopup((id, stack, json) -> s.doc.edit(null, () -> {
            for (JsonObject t : f.targets) {
                for (String k : new String[]{"item_model", "custom_model_data", "item_glint"}) t.remove(k);
                Doc.put(t, "item", json);
                if (json == null) t.addProperty("item_id", id);
                else t.remove("item_id");
            }
        })));
        f.text("O su id", "item_id", "minecraft:diamond", "También puede ser una variable", true);
        f.text("Nombre", "item_name", "el del item", "Sale con los colores de siempre: &a, &l, &#FF55AA");
        f.lines("Lore", "item_lore", 3, "el del item", "Una línea por renglón");
        f.choice("Al pasar el cursor", "item_tooltip", Fields.map("none", "Nada", "name", "Solo su nombre", "lore", "Nombre y lore, sin propiedades", "full", "Todo, con propiedades", "custom", "Mi propio texto"), type.equals("item") ? Json.has(e, "tooltip") ? "custom" : "lore" : "none", "Qué se lee del item. El texto propio se escribe en \"Al pasar el cursor\"");
        f.text("Cantidad", "item_count", "1", null);
        f.flag("Ver la cantidad", "show_count", type.equals("item"), null);
        f.flag("Brillo de encantado", "item_glint", false, null);
        f.text("Modelo", "item_model", "", "Un modelo de tu texture pack: viciont:mi_modelo");
        if (type.equals("item_slot")) image(f, "texture");
    }

    private static String itemName(JsonObject e) {
        JsonObject item = Json.object(e, "item");
        String id = item == null ? Json.string(e, "item_id", Json.string(e, "item", "")) : Json.string(item, "id", "Item propio");
        return id.isEmpty() ? "Elegir..." : id.substring(id.indexOf(':') + 1);
    }

    private static void slots(Fields f) {
        if (!f.section("slots", "Slots")) return;
        Map<String, String> of = Fields.map("container", "Los de esta gui", "player", "La mochila del jugador", "hotbar", "La barra de items");
        if (Json.strings(f.doc.gui, "replace").contains("inventory")) of.putAll(Fields.map("armor", "Armadura", "offhand", "Mano izquierda", "craft", "Crafteo", "craft_result", "Resultado del crafteo"));
        f.choice("De quién", "inventory", of, "container", null);
        f.number("Desde el", "first_slot", 0, "El primer slot que muestra, contando desde 0");
        f.pair("Cols", "columns", 1, "Filas", "rows", 1, "Cuántos a lo ancho y a lo alto");
        f.pair("→", "gap_x", 18, "↓", "gap_y", 18, "De un slot al siguiente. Pegados es 18");
        slotLook(f);
        if (f.targets.size() == 1 && Json.integer(f.targets.getFirst(), "columns", 1) * Json.integer(f.targets.getFirst(), "rows", 1) > 1
                && f.button(Icon.UNGROUP, "Separar uno por uno", "Cada slot queda suelto: lo mueves, lo giras y le pones su textura")) f.screen.explode(f.targets.getFirst());
    }

    private static void slotLook(Fields f) {
        String now = f.get("slot_texture", "");
        f.choice("Dibujo", "slot_texture", now.isEmpty() || now.equals("none") ? Fields.map("", "El del juego", "none", "Ninguno (transparente)") : Fields.map(now, "Textura propia", "", "El del juego", "none", "Ninguno (transparente)"), "", "El cuadrito de detrás del item. Sin él, el item flota sobre tu fondo");
        f.texture("Textura propia", "slot_texture", null);
    }

    private static void ranking(DesignScreen s, Fields f, JsonObject e, boolean one) {
        if (f.section("lista", "Lista de puestos")) {
            f.text("Datos", "entries", "{variable}", "La variable con la lista. {bossbars} trae las barras de jefe");
            if (one && f.button(Icon.EDIT, "Diseñar la fila", "Abre la fila sola para poner sus textos, fondo, cabeza...")) s.openRow(e);
            f.pair("Ancho", "row_width", 120, "Alto", "row_height", 16, "Lo que mide cada fila");
            f.number("Separación", "row_step", 18, "De una fila a la siguiente");
            f.number("Máximo", "max_rows", 10, "Cuántas filas caben");
            f.choice("Hacia", "direction", Fields.map("down", "Abajo", "up", "Arriba", "right", "La derecha", "left", "La izquierda"), "down", null);
        }
        if (f.section("puestos", "Al cambiar de puesto")) {
            f.anim("Cómo se mueve", "change", AnimPopup.Kind.TRAVEL);
            f.anim("El que sube", "up", AnimPopup.Kind.UP);
            f.anim("El que baja", "down", AnimPopup.Kind.DOWN);
            f.color("Color al subir", "up_color", null, true, null);
            f.color("Color al bajar", "down_color", null, true, null);
            f.anim("Fila nueva", "row_enter", AnimPopup.Kind.ENTER);
            f.anim("Fila que se va", "row_exit", AnimPopup.Kind.EXIT);
            if (one && f.button(Icon.SHUFFLE, "Mezclar para probar", "Cambia los puestos de mentira, solo aquí")) s.shuffle(e);
        }
    }
}
