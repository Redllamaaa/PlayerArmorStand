package com.danrus.pas.network;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

public final class ServerProfileCache {
    private static final long TTL_MILLIS = Duration.ofHours(12).toMillis();
    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pas/profile-cache.json");
    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, CompletableFuture<String>> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_REQUEST = new ConcurrentHashMap<>();
    private static final Semaphore LOOKUP_SLOTS = new Semaphore(16);

    private ServerProfileCache() {}

    public static void initialize() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_REQUEST.remove(handler.player.getUUID()));

        try {
            if (Files.exists(FILE)) {
                Entry[] entries = GSON.fromJson(Files.readString(FILE), Entry[].class);
                if (entries != null) {
                    for (Entry entry : entries) {
                        if (entry.name != null && entry.textures != null && System.currentTimeMillis() - entry.savedAt < TTL_MILLIS) {
                            CACHE.put(entry.name.toLowerCase(Locale.ROOT), entry);
                        }
                    }
                }
            }
        } catch (Exception exception) {
            System.err.println("Player Armor Stands: could not read server profile cache: " + exception.getMessage());
        }

        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                ProfileLookupPayload.TYPE, (payload, context) -> {
                    String name = payload.name();
                    ServerPlayer player = context.player();
                    if (payload.textures().length() != 0 || !name.matches("[A-Za-z0-9_]{1,16}")) return;

                    long now = System.currentTimeMillis();
                    Long previous = LAST_REQUEST.put(player.getUUID(), now);
                    if (previous != null && now - previous < 500) return;

                    MinecraftServer server = context.server();
                    String key = name.toLowerCase(Locale.ROOT);
                    Entry cached = CACHE.get(key);
                    if (cached != null && now - cached.savedAt < TTL_MILLIS) {
                        ServerPlayNetworking.send(player, new ProfileLookupResultPayload(name, cached.textures));
                        return;
                    }

                    CompletableFuture<String> lookup = PENDING.computeIfAbsent(key, ignored -> {
                        if (!LOOKUP_SLOTS.tryAcquire()) return null;
                        CompletableFuture<String> request;
                        try {
                            request = fetch(name);
                        } catch (RuntimeException exception) {
                            LOOKUP_SLOTS.release();
                            return CompletableFuture.failedFuture(exception);
                        }
                        request.whenComplete((textures, error) -> LOOKUP_SLOTS.release());
                        return request;
                    });
                    if (lookup == null) {
                        ServerPlayNetworking.send(player, new ProfileLookupResultPayload(name, ""));
                        return;
                    }
                    lookup.whenComplete((textures, error) -> PENDING.remove(key, lookup));
                    lookup.whenComplete((textures, error) -> server.execute(() -> {
                        if (error == null && textures != null) {
                            Entry entry = new Entry(name, textures, System.currentTimeMillis());
                            CACHE.put(key, entry);
                            if (CACHE.size() > 10_000) {
                                CACHE.values().stream().min(java.util.Comparator.comparingLong(entryValue -> entryValue.savedAt))
                                        .ifPresent(oldest -> CACHE.remove(oldest.name.toLowerCase(Locale.ROOT), oldest));
                            }
                            save();
                        }
                        if (player.isRemoved()) return;
                        ServerPlayNetworking.send(player, new ProfileLookupResultPayload(name,
                                error == null && textures != null && textures.length() <= 16_384 ? textures : ""));
                    }));
                });
    }

    private static CompletableFuture<String> fetch(String name) {
        HttpRequest uuidRequest = HttpRequest.newBuilder(URI.create(
                        "https://api.mojang.com/users/profiles/minecraft/" + name))
                .timeout(Duration.ofSeconds(10)).GET().build();
        return HTTP.sendAsync(uuidRequest, HttpResponse.BodyHandlers.ofString())
                .thenCompose(response -> {
                    if (response.statusCode() != 200) return CompletableFuture.completedFuture(null);
                    JsonObject profile = JsonParser.parseString(response.body()).getAsJsonObject();
                    String uuid = profile.get("id").getAsString();
                    HttpRequest textureRequest = HttpRequest.newBuilder(URI.create(
                                    "https://sessionserver.mojang.com/session/minecraft/profile/" + uuid))
                            .timeout(Duration.ofSeconds(10)).GET().build();
                    return HTTP.sendAsync(textureRequest, HttpResponse.BodyHandlers.ofString())
                            .thenApply(textureResponse -> {
                                if (textureResponse.statusCode() != 200) return null;
                                JsonObject body = JsonParser.parseString(textureResponse.body()).getAsJsonObject();
                                String value = body.getAsJsonArray("properties").get(0).getAsJsonObject().get("value").getAsString();
                                return value.length() <= 16_384 ? value : null;
                            });
                });
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(CACHE.values()));
        } catch (IOException exception) {
            System.err.println("Player Armor Stands: could not save server profile cache: " + exception.getMessage());
        }
    }

    private static final class Entry {
        private String name;
        private String textures;
        private long savedAt;

        private Entry(String name, String textures, long savedAt) {
            this.name = name;
            this.textures = textures;
            this.savedAt = savedAt;
        }
    }
}
