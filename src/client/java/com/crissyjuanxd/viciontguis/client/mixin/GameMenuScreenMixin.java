package com.crissyjuanxd.viciontguis.client.mixin;

import com.crissyjuanxd.viciontguis.client.editor.EditorData;
import com.crissyjuanxd.viciontguis.client.network.SyncNetwork;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** El botón del editor en el menú de pausa, solo para quien puede editar. */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {
    protected GameMenuScreenMixin(Text title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void viciontguis$button(CallbackInfo ci) {
        if (((GameMenuScreen) (Object) this).shouldShowMenu() && SyncNetwork.canEdit())
            addDrawableChild(ButtonWidget.builder(Text.literal("ViciontGuis"), b -> EditorData.open()).dimensions(6, 6, 90, 20).build());
    }
}
