package com.danrus.pas.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ProfileLookupResultPayload(String name, String textures) implements CustomPacketPayload {
    public static final Type<ProfileLookupResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("pas", "profile_lookup_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProfileLookupResultPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ProfileLookupResultPayload::name,
                    ByteBufCodecs.STRING_UTF8, ProfileLookupResultPayload::textures, ProfileLookupResultPayload::new);

    @Override
    public Type<ProfileLookupResultPayload> type() {
        return TYPE;
    }
}
