package com.danrus.pas.mixin;

import com.danrus.pas.render.item.PasSpecialModelRenderer;
import com.danrus.pas.utils.mc.Id;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpecialModelRenderers.class)
public class SpecialModelRenderersMixin {

    @Inject(
            method = "bootstrap",
            at = @At("RETURN")
    )
    private static void bootstrapInject(net.minecraft.core.WritableRegistry<com.mojang.serialization.MapCodec<? extends net.minecraft.client.renderer.special.SpecialModelRenderer.Unbaked<?>>> registry, CallbackInfo ci) {
        net.minecraft.core.Registry.register(registry, Id.pas("armor_stand"), PasSpecialModelRenderer.Unbaked.MAP_CODEC);
    }
}
