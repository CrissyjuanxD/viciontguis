package com.crissyjuanxd.viciontguis.client.editor;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Proxy;

/** FancyMenu pone su barra de personalizar arriba de cualquier pantalla: en el editor taparía las pestañas. */
public final class FancyMenuFix {
    private FancyMenuFix() {}

    public static void apply() {
        if (!FabricLoader.getInstance().isModLoaded("fancymenu")) return;
        try {
            Class<?> screens = Class.forName("de.keksuccino.fancymenu.customization.ScreenCustomization");
            Class<?> rule = Class.forName("de.keksuccino.fancymenu.customization.ScreenCustomization$ScreenBlacklistRule");
            String ours = EditorScreen.class.getPackageName();
            Object skip = Proxy.newProxyInstance(rule.getClassLoader(), new Class<?>[]{rule}, (self, method, args) -> switch (method.getName()) {
                case "isScreenBlacklisted" -> args[0] instanceof String name && name.startsWith(ours);
                case "hashCode" -> System.identityHashCode(self);
                case "equals" -> self == args[0];
                default -> "ViciontGuis";
            });
            screens.getMethod("addScreenBlacklistRule", rule).invoke(null, skip);
        } catch (ReflectiveOperationException | LinkageError e) {
            // Otra versión de FancyMenu: solo se ve su barra
        }
    }
}
