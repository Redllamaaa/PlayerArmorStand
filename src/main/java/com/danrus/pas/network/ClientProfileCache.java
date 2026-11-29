package com.danrus.pas.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientProfileCache {
    private static final Map<String, CompletableFuture<Optional<String>>> PENDING = new ConcurrentHashMap<>();

    private ClientProfileCache() {}

    public static void initialize() {
        ClientPlayNetworking.registerGlobalReceiver(ProfileLookupResultPayload.TYPE, (payload, context) -> {
            CompletableFuture<Optional<String>> future = PENDING.remove(payload.name().toLowerCase(Locale.ROOT));
            if (future != null) {
                future.complete(payload.textures().isEmpty() ? Optional.empty() : Optional.of(payload.textures()));
            }
        });
    }

    public static CompletableFuture<Optional<String>> lookup(String name) {
        if (!ClientPlayNetworking.canSend(ProfileLookupPayload.TYPE) || !name.matches("[A-Za-z0-9_]{1,16}")) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        String key = name.toLowerCase(Locale.ROOT);
        CompletableFuture<Optional<String>> future = new CompletableFuture<>();
        CompletableFuture<Optional<String>> existing = PENDING.putIfAbsent(key, future);
        if (existing != null) return existing;

        CompletableFuture.delayedExecutor(2, java.util.concurrent.TimeUnit.SECONDS)
                .execute(() -> future.complete(Optional.empty()));
        future.whenComplete((result, error) -> PENDING.remove(key, future));
        ClientPlayNetworking.send(new ProfileLookupPayload(name, ""));
        return future;
    }
}
