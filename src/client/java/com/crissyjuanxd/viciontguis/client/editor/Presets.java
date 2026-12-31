package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTexts;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

/** Los objetos y las guis ya hechas que se ofrecen al agregar algo. */
final class Presets {
    /** group: los datos del grupo si van unidos, o null. */
    record Preset(String label, String about, Icon icon, List<JsonObject> elements, JsonObject group) {}

    record Template(String label, String about, JsonObject gui) {}

    private Presets() {}

    // En estos textos las comillas simples valen por dobles, para que se puedan leer
    static JsonObject json(String s) { return JsonParser.parseString(GuiTexts.fromTyped(s.replace('\'', '"'))).getAsJsonObject(); }

    private static Preset one(String label, String about, Icon icon, String element) { return new Preset(label, about, icon, List.of(json(element)), null); }

    private static Preset many(String label, String about, Icon icon, String... elements) {
        List<JsonObject> list = new ArrayList<>();
        for (String e : elements) {
            JsonObject o = json(e);
            o.addProperty("group", "barra");
            list.add(o);
        }
        return new Preset(label, about, icon, list, json("{'id':'barra'}"));
    }

    static JsonObject slots(String inventory, int columns, int rows, int x, int y) {
        JsonObject o = json("{'type':'slots','id':'slots'}");
        o.addProperty("id", switch (inventory) { case "player" -> "mochila"; case "hotbar" -> "barra_items"; case "armor" -> "armadura"; default -> "slots"; });
        o.addProperty("inventory", inventory);
        o.addProperty("columns", columns);
        o.addProperty("rows", rows);
        o.addProperty("x", x);
        o.addProperty("y", y);
        return o;
    }

    static List<Preset> objects(boolean container) {
        List<Preset> l = new ArrayList<>();
        l.add(one("Imagen", "Cualquier textura, también animada", Icon.IMAGE, "{'type':'image','id':'imagen','texture':'minecraft:textures/item/nether_star.png','width':32,'height':32}"));
        l.add(one("Texto", "Con colores, letras y efectos", Icon.TEXT, "{'type':'text','id':'texto','text':'Tu texto'}"));
        l.add(one("Cartel", "Texto con su fondo, que crece solo con lo que escribas", Icon.SIGN, "{'type':'text_box','id':'cartel','text':'&d&lAviso\\nEscribe aquí lo que quieras','padding':8,'bg_color':'#D0201430','color2':'#D0381B5C','border':1,'border_color':'#8A4FD0','radius':4}"));
        l.add(one("Botón", "Una textura que hace algo al pulsarla", Icon.BUTTON, "{'type':'custom_button','id':'boton','texture':'minecraft:textures/gui/sprites/widget/button.png','hover_texture':'minecraft:textures/gui/sprites/widget/button_highlighted.png','width':90,'height':20,'slice':3,'hover':'grow','press':'shrink','click_sound':'minecraft:ui.button.click'}"));
        l.add(one("Cuadro", "Un fondo de color, liso o degradado", Icon.RECT, "{'type':'rect','id':'cuadro','width':100,'height':50,'color':'#D0201430','color2':'#D0381B5C','border':1,'border_color':'#8A4FD0','radius':4}"));
        l.add(one("Item", "Del juego, de tus plugins o hecho aquí", Icon.ITEM, "{'type':'item','id':'item','item_id':'minecraft:totem_of_undying','width':32,'height':32}"));
        l.add(one("Texto largo", "Un párrafo que salta de línea solo", Icon.RICH, "{'type':'rich_text','id':'mensaje','message':'Un texto largo que salta de línea solo cuando llega al ancho.','max_width':150}"));
        if (container) l.add(new Preset("Slots de la gui", "Los slots propios de este inventario", Icon.SLOTS, List.of(slots("container", 3, 2, 0, 0)), null));
        if (container) l.add(new Preset("Slots del jugador", "Su mochila, donde tú quieras", Icon.SLOTS, List.of(slots("player", 9, 3, 0, 0)), null));
        if (container) l.add(new Preset("Barra de items", "Sus 9 slots de abajo", Icon.SLOTS, List.of(slots("hotbar", 9, 1, 0, 0)), null));
        l.add(one("Ranura propia", "Un sitio extra para un item: anillo, amuleto...", Icon.SLOT, "{'type':'custom_slot','id':'ranura'}"));
        l.add(one("Lista de puestos", "Filas que suben y bajan solas", Icon.RANKING, "{'type':'ranking','id':'lista','entries':'{top}','row_width':120,'row_height':16,'row_step':18,'max_rows':5,'row':[{'type':'rect','id':'fondo','width':'100%','height':'100%','color':'#B0201430','radius':3},{'type':'text','id':'puesto','text':'{puesto}','anchor':'left','x':8,'y':-3,'scale':0.8,'color':'#D9A6FF'},{'type':'text','id':'nombre','text':'{nombre}','text_align':'left','anchor':'left','x':18,'y':-3,'scale':0.8},{'type':'text','id':'valor','text':'{valor}','text_align':'right','anchor':'right','x':-6,'y':-3,'scale':0.8,'color':'#FFE27A'}]}"));
        l.add(new Preset("Zona que se desplaza", "Lo que no cabe se baja con la rueda, con barra o sin ella", Icon.SCROLL, List.of(json("{'type':'scroll','id':'zona','width':150,'height':80}"), json(page("zona", 138, -6, -40))), null));
        l.add(one("Escribir", "Un campo para que el jugador escriba", Icon.INPUT, "{'type':'text_input','id':'escrito','width':120,'height':20,'placeholder':'Escribe aquí'}"));
        l.add(one("Cabeza", "La cara de un jugador", Icon.HEAD, "{'type':'head','id':'cabeza','width':24,'height':24}"));
        l.add(one("Jugador", "El jugador entero, mirando al cursor", Icon.ENTITY, "{'type':'player','id':'jugador','width':50,'height':80,'entity_scale':34}"));
        l.add(one("Mob", "Cualquier mob del juego", Icon.ENTITY, "{'type':'entity','id':'mob','entity_id':'minecraft:allay','width':50,'height':60,'entity_scale':40}"));
        l.add(one("Zona invisible", "Se puede pulsar pero no se ve", Icon.ZONE, "{'type':'invisible_button','id':'zona','width':60,'height':30}"));
        return l;
    }

    static List<Preset> bars() {
        List<Preset> l = new ArrayList<>();
        l.add(many("Jefe", "La barra de jefe que haya, de cualquier plugin, con tu diseño", Icon.BAR,
                "{'type':'progress_bar','id':'vida_jefe','progress':'{bossbar_vida}','width':200,'height':9,'color':'#E8344E','color2':'#7A1030','border':1,'border_color':'#140810','radius':3,'empty_color':'#C0200C18','ghost_color':'#FFE9B0','progress_speed':8,'bar_effect':'shine','on_down':'shake','low_anim':'glow'}",
                "{'type':'text','id':'nombre_jefe','text':'{bossbar_nombre}','y':-17,'scale':1.1,'style':'full'}"));
        l.add(many("Vida", "Verde, amarilla y roja; late cuando queda poca", Icon.BAR,
                "{'type':'progress_bar','id':'vida','progress':'{vida} / {vida_max}','width':110,'height':11,'color':'#53E06A','value_colors':['#E8344E','#F2C53C','#53E06A'],'border':1,'border_color':'#10180F','radius':5,'empty_color':'#C0121A12','ghost_color':'#FFFFFF','progress_speed':8,'on_down':'shake','low_anim':'pulse'}",
                "{'type':'text','id':'vida_texto','text':'{vida:0}/{vida_max:0}','y':-4,'scale':0.8,'style':'shadow'}"));
        l.add(many("Combustible", "Vertical, por partes y con rayas", Icon.BAR,
                "{'type':'progress_bar','id':'fuel','progress':'0.7','direction':'bottom_to_top','width':14,'height':70,'color':'#FF9A2E','color2':'#C2410C','border':1,'border_color':'#1A0F08','radius':3,'empty_color':'#C01C120A','segments':7,'segment_gap':1,'progress_speed':6,'bar_effect':'stripes'}",
                "{'type':'item','id':'fuel_icono','item_id':'minecraft:lava_bucket','item_tooltip':'none','width':14,'height':14,'y':45}"));
        l.add(many("Poder", "Un aro que se llena alrededor de un icono", Icon.BAR,
                "{'type':'progress_bar','id':'poder','progress':'0.65','shape':'ring','ring_width':5,'width':44,'height':44,'color':'#7C5CFF','color2':'#39E0FF','empty_color':'#90150F2A','progress_speed':6}",
                "{'type':'item','id':'poder_icono','item_id':'minecraft:ender_eye','item_tooltip':'none','width':22,'height':22}"));
        l.add(one("Energía", "Se llena de trozo en trozo", Icon.BAR, "{'type':'progress_bar','id':'energia','progress':'0.6','width':120,'height':8,'color':'#39E0FF','empty_color':'#90102030','segments':10,'segment_gap':2,'segment_snap':true,'radius':2,'progress_speed':10}"));
        l.add(one("Desde el centro", "Se encoge hacia el medio", Icon.BAR, "{'type':'progress_bar','id':'aguante','progress':'0.8','direction':'center_horizontal','width':120,'height':5,'color':'#FFFFFF','color2':'#C9B8FF','empty_color':'#60000000','radius':2,'progress_speed':10}"));
        l.add(one("Experiencia", "La tuya, con brillo", Icon.BAR, "{'type':'progress_bar','id':'experiencia','progress':'{xp}','width':150,'height':6,'color':'#B9FF5A','color2':'#4FA81E','border':1,'border_color':'#10180A','empty_color':'#C0141C0C','progress_speed':6,'bar_effect':'shine','on_up':'glow'}"));
        l.add(one("Como la del juego", "Con las texturas de la bossbar, para cambiarlas por las tuyas", Icon.BAR, "{'type':'progress_bar','id':'bossbar','progress':'{bossbar_vida}','texture':'minecraft:textures/gui/sprites/boss_bar/purple_background.png','progress_texture':'minecraft:textures/gui/sprites/boss_bar/purple_progress.png','width':182,'height':5,'progress_speed':8}"));
        l.add(many("Deslizador", "Se arrastra: para elegir una cantidad", Icon.BAR,
                "{'type':'progress_bar','id':'cantidad','progress':'{cantidad} / 100','drag_var':'cantidad','drag_min':0,'drag_max':100,'drag_step':1,'width':120,'height':10,'color':'#B04DFF','color2':'#6B21C8','border':1,'border_color':'#1A0B2B','radius':4,'empty_color':'#C01B1127'}",
                "{'type':'text','id':'cantidad_texto','text':'{cantidad}','y':-17,'scale':1}"));
        l.add(one("Todas las barras de jefe", "Una debajo de otra; suben y bajan solas", Icon.RANKING, BOSS_LIST));
        return l;
    }

    private static final String BOSS_LIST = "{'type':'ranking','id':'jefes','entries':'{bossbars}','anchor':'top_center','y':20,'row_width':200,'row_height':24,'row_step':26,'max_rows':4,'row_enter':'slide_down','row_exit':'fade','change':'slide','row':["
            + "{'type':'progress_bar','id':'vida','progress':'{vida}','y':5,'width':190,'height':8,'color':'{color}','border':1,'border_color':'#120A18','radius':3,'empty_color':'#C0180F22','ghost_color':'#FFFFFF','progress_speed':8,'bar_effect':'shine','on_down':'shake'},"
            + "{'type':'text','id':'nombre','text':'{nombre}','y':-12,'scale':1,'style':'full'}]}";

    private static final String PANEL = "{'type':'rect','id':'panel','width':190,'height':%d,'color':'#E8201430','color2':'#E82E1550','border':1,'border_color':'#8A4FD0','radius':6}";

    static List<Template> templates(String target) {
        List<Template> l = new ArrayList<>();
        l.add(new Template("Vacía", "Empezar de cero", gui()));
        switch (target) {
            case "screen" -> {
                l.add(new Template("Menú", "Un panel con título y tres botones", gui(PANEL.formatted(130), "{'type':'text','id':'titulo','text':'&lMenú','y':-55,'scale':1.6,'effects':['wave']}",
                        button("boton_1", "", -20), label("texto_1", "Opción 1", -24), button("boton_2", "", 8), label("texto_2", "Opción 2", 4), button("boton_3", "", 36), label("texto_3", "Opción 3", 32))));
                l.add(new Template("Página", "Un texto largo que se baja con la rueda", gui(PANEL.formatted(180), "{'type':'text','id':'titulo','text':'&lTítulo','y':-82,'scale':1.5,'effects':['gradient']}",
                        "{'type':'scroll','id':'pagina','width':170,'height':116,'y':-4}", page("pagina", 158, -5, -62),
                        "{'type':'custom_button','id':'cerrar','texture':'minecraft:textures/gui/sprites/widget/button.png','hover_texture':'minecraft:textures/gui/sprites/widget/button_highlighted.png','width':80,'height':18,'slice':3,'y':72,'hover':'grow','press':'shrink','click_sound':'minecraft:ui.button.click','on_click':[{'do':'close'}]}", label("cerrar_texto", "Cerrar", 68))));
                l.add(new Template("Aviso", "Un mensaje con un botón para cerrar", gui(PANEL.formatted(90), "{'type':'text','id':'titulo','text':'&lAviso','y':-36,'scale':1.5}",
                        "{'type':'rich_text','id':'mensaje','message':'Escribe aquí lo que quieras contar.','x':-80,'y':-14,'max_width':160}",
                        "{'type':'custom_button','id':'cerrar','texture':'minecraft:textures/gui/sprites/widget/button.png','hover_texture':'minecraft:textures/gui/sprites/widget/button_highlighted.png','width':80,'height':18,'slice':3,'y':28,'hover':'grow','press':'shrink','click_sound':'minecraft:ui.button.click','on_click':[{'do':'close'}]}", label("cerrar_texto", "Entendido", 24))));
            }
            case "hud" -> {
                JsonObject bosses = gui(BOSS_LIST);
                bosses.add("hide_hud", JsonParser.parseString("[\"bossbar\"]"));
                l.add(new Template("Barras de jefe", "Cambia las del juego por las tuyas, de cualquier plugin", bosses));
                JsonObject life = gui("{'type':'progress_bar','id':'vida','anchor':'bottom_center','x':-51,'y':-35,'progress':'{vida} / {vida_max}','width':80,'height':9,'color':'#53E06A','value_colors':['#E8344E','#F2C53C','#53E06A'],'border':1,'border_color':'#10180F','radius':4,'empty_color':'#C0121A12','ghost_color':'#FFFFFF','progress_speed':8,'on_down':'shake','low_anim':'pulse'}",
                        "{'type':'progress_bar','id':'hambre','anchor':'bottom_center','x':51,'y':-35,'progress':'{hambre} / 20','direction':'right_to_left','width':80,'height':9,'color':'#F2A33C','color2':'#B5651D','border':1,'border_color':'#1A120A','radius':4,'empty_color':'#C01C140C','ghost_color':'#FFFFFF','progress_speed':8}",
                        "{'type':'text','id':'vida_texto','anchor':'bottom_center','x':-51,'y':-38,'text':'{vida:0}','scale':0.8,'style':'shadow'}", "{'type':'text','id':'hambre_texto','anchor':'bottom_center','x':51,'y':-38,'text':'{hambre}','scale':0.8,'style':'shadow'}");
                life.add("hide_hud", JsonParser.parseString("[\"health\",\"food\"]"));
                l.add(new Template("Vida y comida", "Barras en lugar de corazones y muslos", life));
                l.add(new Template("Aviso que se va", "Entra por la derecha, dura unos segundos y se apila con los demás", notice("{'type':'text_box','id':'aviso','anchor':'top_right','pivot':'top_right','x':-6,'y':6,'text':'&d&lNuevo aviso\\n&fEscribe aquí lo que pasó','text_align':'left','padding':8,'padding_y':6,'bg_color':'#D0201430','color2':'#D0381B5C','border':1,'border_color':'#8A4FD0','radius':4}", "edge_right", 6, "avisos")));
                l.add(new Template("Título grande", "Letras grandes en el medio, sin fondo", notice("{'type':'text_box','id':'titulo','y':-60,'scale':2.4,'text':'&lViciont\\n-45%&fEmpieza el día {dia_mundo}','effects':['gradient'],'colors':['#B04DFF','#FF8AD8'],'style':'shadow'}", "zoom", 5, null)));
                l.add(new Template("Marcador", "Un cuadro en la esquina con datos", gui("{'type':'rect','id':'panel','anchor':'top_right','x':-55,'y':34,'width':100,'height':56,'color':'#C0201430','border':1,'border_color':'#8A4FD0','radius':4}",
                        "{'type':'text','id':'titulo','anchor':'top_right','x':-55,'y':10,'text':'&lVICIONT','scale':1.1,'effects':['gradient']}", "{'type':'text','id':'dia','anchor':'top_right','x':-99,'y':26,'text':'&7Día &f{dia_mundo}','text_align':'left','scale':0.9}",
                        "{'type':'text','id':'online','anchor':'top_right','x':-99,'y':38,'text':'&7Conectados &f{online}','text_align':'left','scale':0.9}", "{'type':'text','id':'hora','anchor':'top_right','x':-99,'y':50,'text':'&7Hora &f{hora_mundo}','text_align':'left','scale':0.9}")));
            }
            case "over" -> l.add(new Template("Botón al lado", "Un botón pegado al inventario", gui("{'type':'custom_button','id':'boton','texture':'minecraft:textures/gui/sprites/widget/button.png','hover_texture':'minecraft:textures/gui/sprites/widget/button_highlighted.png','slice':3,'x':104,'y':-70,'width':24,'height':24,'hover':'grow','press':'shrink','click_sound':'minecraft:ui.button.click'}",
                    "{'type':'item','id':'icono','item_id':'minecraft:nether_star','item_tooltip':'none','x':104,'y':-70,'width':16,'height':16}")));
            case "container" -> {
                l.add(new Template("Con panel", "Slots, mochila y barra de items sobre un fondo", container(true, "[" + PANEL.formatted(180) + "]")));
                l.add(new Template("Sin fondo", "Solo los slots, flotando, con el inventario aparte", container(false, "[]")));
                JsonObject big = container(true, "[" + PANEL.formatted(180) + "]");
                for (var x : big.getAsJsonArray("elements")) if (x.getAsJsonObject().has("inventory") && x.getAsJsonObject().get("inventory").getAsString().equals("container")) {
                    x.getAsJsonObject().addProperty("rows", 6);
                    x.getAsJsonObject().addProperty("y", -23);
                    x.getAsJsonObject().addProperty("scroll_in", "filas");
                }
                big.getAsJsonArray("elements").add(json("{'type':'scroll','id':'filas','width':162,'height':54,'y':-50,'step':18,'bar_gap':-6}"));
                l.add(new Template("Con desplazamiento", "54 slots en tres filas: se baja con la rueda", big));
                JsonObject ring = container(false, "[]");
                JsonArray a = new JsonArray();
                for (int i = 0; i < 8; i++) {
                    JsonObject o = slots("container", 1, 1, (int) Math.round(Math.sin(i * Math.PI / 4) * 46), (int) Math.round(-Math.cos(i * Math.PI / 4) * 46) - 50);
                    o.addProperty("id", "slot_" + (i + 1));
                    o.addProperty("first_slot", i);
                    a.add(o);
                }
                a.add(json("{'type':'item','id':'centro','item_id':'minecraft:nether_star','item_tooltip':'none','y':-50,'width':32,'height':32,'idle':'float'}"));
                for (var e : ring.getAsJsonArray("elements")) if (!e.getAsJsonObject().get("inventory").getAsString().equals("container")) a.add(e);
                ring.add("elements", a);
                l.add(new Template("Círculo de slots", "Ocho slots alrededor de algo", ring));
            }
            default -> { }
        }
        return l;
    }

    private static String page(String zone, int width, int x, int y) {
        return "{'type':'text_box','id':'pagina_texto','scroll_in':'" + zone + "','pivot':'top_center','x':" + x + ",'y':" + y + ",'width':" + width + ",'padding':4,'text_align':'left','text':'&d&lPrimera parte\\nEscribe todo lo que quieras: lo que no cabe se baja con la rueda, como en una página.\\n\\n&d&lSegunda parte\\nTambién puedes meter imágenes, botones, items o slots en la zona. Elige el objeto y ponlo en Se desplaza en.\\n\\n&d&lTercera parte\\nLa barra se puede quitar, cambiar de color o ponerle una textura.'}";
    }

    private static JsonObject notice(String element, String anim, int seconds, String stack) {
        JsonObject o = gui(element);
        o.addProperty("enter", anim);
        o.addProperty("exit", anim);
        o.addProperty("seconds", seconds);
        if (stack != null) o.addProperty("stack", stack);
        return o;
    }

    private static JsonObject container(boolean panel, String first) {
        JsonObject gui = new JsonObject();
        JsonArray a = JsonParser.parseString(first.replace('\'', '"')).getAsJsonArray();
        a.add(slots("container", 9, 3, 0, -50));
        a.add(slots("player", 9, 3, 0, panel ? 20 : 36));
        a.add(slots("hotbar", 9, 1, 0, panel ? 62 : 78));
        gui.add("elements", a);
        if (!panel) gui.addProperty("dim", "#40000000");
        return gui;
    }

    /** Para rediseñar una pantalla del juego: parte de donde el juego pone cada cosa. */
    static List<Template> replacements(String screen) {
        List<Template> l = new ArrayList<>();
        l.add(new Template("Con panel", "Como el del juego, sobre un panel tuyo", replacement(screen, true)));
        l.add(new Template("Sin fondo", "Solo los slots, sin nada detrás", replacement(screen, false)));
        return l;
    }

    private static JsonObject replacement(String screen, boolean panel) {
        JsonArray a = new JsonArray();
        if (screen.equals("inventory")) {
            if (panel) a.add(json("{'type':'rect','id':'panel','width':180,'height':170,'color':'#E8201430','color2':'#E82E1550','border':1,'border_color':'#8A4FD0','radius':6}"));
            a.add(json("{'type':'player','id':'jugador','x':-38,'y':-40,'width':49,'height':70,'entity_scale':30}"));
            a.add(slots("armor", 1, 4, -72, -40));
            a.add(named(slots("offhand", 1, 1, -3, -13), "mano_izquierda"));
            a.add(named(slots("craft", 2, 2, 27, -48), "crafteo"));
            a.add(named(slots("craft_result", 1, 1, 74, -48), "resultado"));
            a.add(slots("player", 9, 3, 0, 27));
            a.add(slots("hotbar", 9, 1, 0, 67));
        } else {
            // Ancho, alto y altura de los slots propios según la pantalla
            int[] m = switch (screen) { case "chest", "chest_big" -> new int[]{9, 6, -40, 222}; case "chest_small", "shulker" -> new int[]{9, 3, -40, 168}; case "hopper" -> new int[]{5, 1, -38, 133}; case "dispenser" -> new int[]{3, 3, -40, 166}; default -> new int[]{0, 0, 0, 166}; };
            int h = m[3];
            if (panel) a.add(json("{'type':'rect','id':'panel','width':180,'height':" + (h + 4) + ",'color':'#E8201430','color2':'#E82E1550','border':1,'border_color':'#8A4FD0','radius':6}"));
            if (screen.equals("crafting")) {
                a.add(named(slots("container", 1, 1, 44, -40), "resultado"));
                JsonObject grid = named(slots("container", 3, 3, -32, -40), "crafteo");
                grid.addProperty("first_slot", 1);
                a.add(grid);
            } else a.add(slots("container", m[0], m[1], 0, m[2]));
            a.add(slots("player", 9, 3, 0, h / 2 - 57));
            a.add(slots("hotbar", 9, 1, 0, h / 2 - 17));
        }
        JsonObject gui = new JsonObject();
        gui.add("elements", a);
        return gui;
    }

    private static JsonObject named(JsonObject o, String id) {
        o.addProperty("id", id);
        return o;
    }

    private static String button(String id, String more, int y) {
        return "{'type':'custom_button','id':'" + id + "','texture':'minecraft:textures/gui/sprites/widget/button.png','hover_texture':'minecraft:textures/gui/sprites/widget/button_highlighted.png','width':140,'height':22,'slice':3,'y':" + y + ",'hover':'grow','press':'shrink','click_sound':'minecraft:ui.button.click'" + more + "}";
    }

    private static String label(String id, String text, int y) { return "{'type':'text','id':'" + id + "','text':'" + text + "','y':" + y + ",'scale':1}"; }

    private static JsonObject gui(String... elements) {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        for (String e : elements) a.add(json(e));
        o.add("elements", a);
        return o;
    }
}
