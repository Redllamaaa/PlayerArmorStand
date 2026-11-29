package com.danrus.pas.loaders.fabric;

import com.danrus.pas.network.ProfileLookupPayload;
import com.danrus.pas.network.ProfileLookupResultPayload;
import com.danrus.pas.network.ServerProfileCache;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public class FabricServerEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(ProfileLookupPayload.TYPE, ProfileLookupPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ProfileLookupResultPayload.TYPE, ProfileLookupResultPayload.CODEC);
        ServerProfileCache.initialize();
    }
}
