package com.danrus.pas.compat.armorposer.mixin;

//? if armorposer {

/*import com.danrus.pas.render.gui.PasConfiguratorScreen;
import com.danrus.pas.impl.namer.ArmorPoserNamer;
import com.mrbysco.armorposer.client.gui.ArmorStandScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorStandScreen.class)
public abstract class ArmorStandScreenMixin extends Screen {

    @Unique
    private Button configuratorButton = Button.builder(Component.translatable("pas.buttons.configurator"),
                    button -> Minecraft.getInstance().setScreenAndShow(new PasConfiguratorScreen(new ArmorPoserNamer((ArmorStandScreen) (Object) this))))
            .tooltip(Tooltip.create(Component.translatable("pas.buttons.configurator.tooltip")))
            .bounds(10, 10, 150, 20)
            .build();

    protected ArmorStandScreenMixin(Component title) {
        super(title);
    }


    @Inject(
            method = "init",
            at = @At("TAIL")
    )
    private void pas$init(CallbackInfo ci) {
        ArmorStandScreen screen = (ArmorStandScreen) (Object) this;
        configuratorButton.setPosition(screen.width / 2 - configuratorButton.getWidth() / 2, screen.height - 50);
        addRenderableWidget(configuratorButton);
    }
}
*///?}
