package com.crissyjuanxd.viciontguis.client.gui.engine;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Las variables que se escriben como {nombre} en textos, barras, texturas y condiciones.
 * Primero mandan las que envía el plugin; las del propio juego las calcula el mod y no gastan red.
 */
public final class GuiVars {
    public record Local(String name, String about, Function<ClientPlayerEntity, String> value) {}

    private static final Map<String, String> SERVER = new ConcurrentHashMap<>();
    /** Valores de prueba del editor: pisan a todos mientras se edita. */
    public static final Map<String, String> TEST = new ConcurrentHashMap<>();
    public static final Map<String, Local> LOCALS = new LinkedHashMap<>();

    private GuiVars() {}

    private static void local(String name, String about, Function<ClientPlayerEntity, String> value) {
        LOCALS.put(name, new Local(name, about, value));
    }

    static {
        local("jugador", "Nombre del jugador", p -> p.getName().getString());
        local("vida", "Vida actual", p -> num(p.getHealth()));
        local("vida_max", "Vida máxima", p -> num(p.getMaxHealth()));
        local("absorcion", "Corazones amarillos", p -> num(p.getAbsorptionAmount()));
        local("hambre", "Comida, de 0 a 20", p -> num(p.getHungerManager().getFoodLevel()));
        local("saturacion", "Saturación", p -> num(p.getHungerManager().getSaturationLevel()));
        local("armadura", "Puntos de armadura", p -> num(p.getArmor()));
        local("aire", "Aire bajo el agua, de 0 a 1", p -> num(Math.max(0, p.getAir()) / (float) Math.max(1, p.getMaxAir())));
        local("nivel", "Nivel de experiencia", p -> num(p.experienceLevel));
        local("xp", "Barra de experiencia, de 0 a 1", p -> num(p.experienceProgress));
        local("x", "Coordenada X", p -> num(p.getBlockX()));
        local("y", "Coordenada Y", p -> num(p.getBlockY()));
        local("z", "Coordenada Z", p -> num(p.getBlockZ()));
        local("mirando", "Hacia dónde mira", p -> facing(p.getHorizontalFacing()));
        local("mundo", "Dimensión en la que está", p -> p.getEntityWorld().getRegistryKey().getValue().getPath());
        local("bioma", "Bioma", p -> p.getEntityWorld().getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse(""));
        local("dia_mundo", "Día del mundo", p -> num(p.getEntityWorld().getTimeOfDay() / 24000L));
        local("hora_mundo", "Hora del mundo", p -> clock(p.getEntityWorld().getTimeOfDay()));
        local("es_noche", "si o no", p -> p.getEntityWorld().getTimeOfDay() % 24000L > 12542 && p.getEntityWorld().getTimeOfDay() % 24000L < 23460 ? "si" : "no");
        local("llueve", "si o no", p -> p.getEntityWorld().isRaining() ? "si" : "no");
        local("agachado", "si o no", p -> p.isSneaking() ? "si" : "no");
        local("corriendo", "si o no", p -> p.isSprinting() ? "si" : "no");
        local("en_agua", "si o no", p -> p.isSubmergedInWater() ? "si" : "no");
        local("item_mano", "Nombre del item en la mano", p -> p.getMainHandStack().isEmpty() ? "" : p.getMainHandStack().getName().getString());
        local("item_cantidad", "Cantidad en la mano", p -> num(p.getMainHandStack().getCount()));
        local("item_durabilidad", "Durabilidad del item, de 0 a 1", p -> durability(p.getMainHandStack()));
        local("casco_durabilidad", "Durabilidad del casco", p -> durability(p.getEquippedStack(EquipmentSlot.HEAD)));
        local("peto_durabilidad", "Durabilidad del peto", p -> durability(p.getEquippedStack(EquipmentSlot.CHEST)));
        local("pantalones_durabilidad", "Durabilidad de los pantalones", p -> durability(p.getEquippedStack(EquipmentSlot.LEGS)));
        local("botas_durabilidad", "Durabilidad de las botas", p -> durability(p.getEquippedStack(EquipmentSlot.FEET)));
        local("online", "Jugadores conectados", p -> num(p.networkHandler.getPlayerList().size()));
        local("ping", "Ping en ms", p -> { PlayerListEntry e = p.networkHandler.getPlayerListEntry(p.getUuid()); return e == null ? "0" : num(e.getLatency()); });
        local("fps", "FPS", p -> num(MinecraftClient.getInstance().getCurrentFps()));
        local("hora", "Hora de la PC", p -> LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        local("bossbar_hay", "si o no: hay alguna barra de jefe", p -> BossBars.first() == null ? "no" : "si");
        local("bossbar_nombre", "Nombre de la primera barra de jefe", p -> BossBars.first() == null ? "" : BossBars.name(BossBars.first()));
        local("bossbar_vida", "Primera barra de jefe, de 0 a 1", p -> BossBars.first() == null ? "0" : BossBars.percent(BossBars.first()));
        local("bossbar_color", "Color de la primera barra de jefe", p -> BossBars.first() == null ? "#FFFFFF" : BossBars.color(BossBars.first()));
        local("bossbars", "Todas las barras de jefe, para una lista", p -> BossBars.list());
        local("modo", "Modo de juego", p -> { PlayerListEntry e = p.networkHandler.getPlayerListEntry(p.getUuid()); return e == null ? "" : e.getGameMode().asString(); });
    }

    private static String facing(Direction d) {
        return switch (d) { case NORTH -> "norte"; case SOUTH -> "sur"; case EAST -> "este"; case WEST -> "oeste"; default -> ""; };
    }

    private static String clock(long time) {
        long t = (time + 6000L) % 24000L;
        return String.format(Locale.ROOT, "%02d:%02d", t / 1000, t % 1000 * 60 / 1000);
    }

    private static String durability(ItemStack s) {
        return s.isEmpty() || !s.isDamageable() ? "1" : num(1f - s.getDamage() / (float) s.getMaxDamage());
    }

    /** Número sin decimales sobrantes. */
    public static String num(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return String.valueOf((long) d);
        String s = String.format(Locale.ROOT, "%.2f", d);
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }

    public static void set(String name, String value) {
        if (value == null) SERVER.remove(name);
        else SERVER.put(name, value);
    }

    public static void clear() {
        SERVER.clear();
        TEST.clear();
    }

    public static Map<String, String> server() { return SERVER; }

    /** Las propias de la gui (own) pisan a las del plugin, y estas a las del juego. null si no existe. */
    public static String get(String name, Map<String, String> own) {
        String key = name;
        String format = null;
        int colon = name.lastIndexOf(':');
        if (colon > 0) {
            key = name.substring(0, colon);
            format = name.substring(colon + 1);
        }
        String v = raw(key, own);
        if (v == null && format != null) { v = raw(name, own); format = null; }
        return v == null || format == null ? v : format(v, format);
    }

    private static String raw(String key, Map<String, String> own) {
        String v = TEST.get(key);
        if (v != null) return v;
        if (own != null) {
            v = own.get(key);
            if (v != null) return v;
        }
        v = SERVER.get(key);
        if (v != null) return v;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        Local local = LOCALS.get(key);
        if (local == null || player == null) return null;
        try {
            return local.value().apply(player);
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** {dinero:,} separa miles, {vida:0} y {vida:1} fijan decimales, {vida:%} lo pasa a porcentaje, {nombre:mayus} a mayúsculas. */
    private static String format(String v, String format) {
        if (format.equalsIgnoreCase("mayus")) return v.toUpperCase();
        if (format.equalsIgnoreCase("minus")) return v.toLowerCase();
        double d;
        try {
            d = Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            return v;
        }
        return switch (format) {
            case "," -> String.format(Locale.US, "%,d", Math.round(d)).replace(',', '.');
            case "%" -> Math.round(d * 100) + "%";
            case "k" -> Math.abs(d) >= 1e6 ? num(Math.floor(d / 1e5) / 10) + "M" : Math.abs(d) >= 1e3 ? num(Math.floor(d / 100) / 10) + "k" : num(d);
            case "t" -> { long s = Math.max(0, (long) d); yield s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60); }
            default -> {
                if (format.length() == 1 && Character.isDigit(format.charAt(0))) yield String.format(Locale.ROOT, "%." + format + "f", d);
                yield v;
            }
        };
    }

    public static boolean has(String text) {
        return text != null && text.indexOf('{') >= 0;
    }

    /** Cambia las {variables} por su valor. Las que no existen se dejan tal cual. */
    public static String fill(String text, Map<String, String> own) {
        if (!has(text)) return text;
        StringBuilder out = new StringBuilder(text.length() + 16);
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '{') {
                int end = text.indexOf('}', i);
                if (end > i + 1 && end - i < 80) {
                    String v = get(text.substring(i + 1, end), own);
                    if (v != null) {
                        out.append(v);
                        i = end + 1;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }
}
