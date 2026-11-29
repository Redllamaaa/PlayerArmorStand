package com.danrus.pas.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ProfileLookupPayload(String name, String textures) implements CustomPacketPayload {
    public static final Type<ProfileLookupPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("pas", "profile_lookup"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProfileLookupPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ProfileLookupPayload::name,
                    ByteBufCodecs.STRING_UTF8, ProfileLookupPayload::textures, ProfileLookupPayload::new);

    @Override
    public Type<ProfileLookupPayload> type() {
        return TYPE;
    }
}
