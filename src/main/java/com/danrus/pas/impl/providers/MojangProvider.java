package com.danrus.pas.impl.providers;

import com.danrus.pas.PlayerArmorStandsClient;
import com.danrus.pas.api.DownloadStatus;
import com.danrus.pas.api.data.DataHolder;
import com.danrus.pas.impl.data.common.AbstractDataRepository;
import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.api.data.TextureProvider;
import com.danrus.pas.api.reg.InfoTranslators;
import com.danrus.pas.impl.data.common.DiskDataProvider;
import com.danrus.pas.impl.features.CapeFeature;
import com.danrus.pas.impl.features.SkinProviderFeature;
import com.danrus.pas.impl.holder.CapeData;
import com.danrus.pas.impl.holder.SkinData;
import com.danrus.pas.managers.OverlayMessageManger;
import com.danrus.pas.managers.PasManager;
import com.danrus.pas.network.ClientProfileCache;
import com.danrus.pas.utils.net.MojangUtils;
import com.danrus.pas.utils.net.RestHelper;
import com.danrus.pas.utils.net.TextureDownloader;
import com.danrus.pas.utils.files.EncodeUtils;
import com.google.gson.Gson;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class MojangProvider implements TextureProvider {

    private static final MojangProvider INSTANCE = new MojangProvider();

    private static final String SESSION_SERVER_URL = "https://sessionserver.mojang.com/session/minecraft/profile/";
    private static final Logger log = LoggerFactory.getLogger(MojangProvider.class);


    private final Map<String, CompletableFuture<Void>> activeDownloads = new ConcurrentHashMap<>();
    private final Gson gson = new Gson();
    private final String literal = "M";

    private MojangProvider() {}

    public static MojangProvider getInstance() {
        return INSTANCE;
    }

    @Override
    public String getLiteral() {
        return literal;
    }

    @Override
    public CompletableFuture<Void> load(NameInfo info) {
        String downloadKey = info.compile();
        CompletableFuture<Void> created = new CompletableFuture<>();
        CompletableFuture<Void> existing = activeDownloads.putIfAbsent(downloadKey, created);
        if (existing != null) {
            PlayerArmorStandsClient.LOGGER.info("MojangProvider: Reusing active download for " + info.base());
            return existing;
        }

        if (!MojangUtils.isNicknameValid(info.base())) {
            OverlayMessageManger.getInstance().showInvalidNameMessage(info.base());
            log.error("Invalid nickname: {}", info.base());
            invalidateAllData(info);
            created.completeExceptionally(
                    new IllegalArgumentException("Invalid nickname: " + info.base()));
            activeDownloads.remove(downloadKey, created);
            return created;
        }

        try {
            initializeDownload(info);
            downloadProfile(info).whenComplete((ignored, throwable) -> {
                if (throwable == null) {
                    created.complete(null);
                } else {
                    created.completeExceptionally(throwable);
                }
            });
        } catch (Exception exception) {
            created.completeExceptionally(exception);
        }

        created.whenComplete((ignored, throwable) ->
                activeDownloads.remove(downloadKey, created));
        return created;
    }

    private void initializeDownload(NameInfo info) {
        PlayerArmorStandsClient.LOGGER.info("MojangProvider: Downloading textures for " + info);
        OverlayMessageManger.getInstance().showDownloadMessage(info.base());

        if (ownsSkin(info)) {
            SkinData skinData = new SkinData();
            skinData.setStatus(DownloadStatus.IN_PROGRESS);
            PasManager.getInstance().getSkinDataManager().store(info, skinData);
        }

        if (ownsCape(info)) {
            CapeData capeData = new CapeData();
            capeData.setStatus(DownloadStatus.IN_PROGRESS);
            PasManager.getInstance().getCapeDataManager().store(info, capeData);
        }
    }

    private CompletableFuture<Void> downloadProfile(NameInfo info) {
        return ClientProfileCache.lookup(info.base()).thenCompose(cached -> {
                    if (cached.isPresent()) {
                        try {
                            if (cached.get().length() <= 16_384) {
                                TexturedProfile profile = decodeTexturedProfile(cached.get());
                                if (isValidTexturedProfile(profile) && hasSafeTextureUrls(profile)) {
                                    return processTexturedProfile(profile, info);
                                }
                            }
                        } catch (RuntimeException ignored) {}
                    }
                    return MojangUtils.getUUID(info)
                            .thenCompose(this::downloadTexturedProfile)
                            .thenCompose(profile -> processTexturedProfile(profile, info));
                })
                .whenComplete((ignored, throwable) -> {
                    if (throwable != null) {
                        doFail(info);
                        PlayerArmorStandsClient.LOGGER.error(
                                "MojangProvider: Failed to download for " + info,
                                throwable);
                    }
                });
    }



    private CompletableFuture<TexturedProfile> downloadTexturedProfile(String uuid) {
        return RestHelper.get(SESSION_SERVER_URL + uuid)
                .thenApply(response -> {
                    Profile profile = gson.fromJson(response, Profile.class);
                    if (!isValidProfile(profile)) {
                        throw new RuntimeException("Invalid profile");
                    }

                    TexturedProfile texturedProfile = decodeTexturedProfile(profile.properties[0].value);

                    if (!isValidTexturedProfile(texturedProfile)) {
                        throw new RuntimeException("Invalid textured profile");
                    }

                    return texturedProfile;
                });
    }

    private TexturedProfile decodeTexturedProfile(String encoded) {
        return gson.fromJson(EncodeUtils.decodeBase64(encoded), TexturedProfile.class);
    }

    private boolean hasSafeTextureUrls(TexturedProfile profile) {
        return isSafeTextureUrl(profile.textures.SKIN == null ? null : profile.textures.SKIN.url)
                && isSafeTextureUrl(profile.textures.CAPE == null ? null : profile.textures.CAPE.url);
    }

    private boolean isSafeTextureUrl(String url) {
        return url == null || url.matches("https://textures\\.minecraft\\.net/texture/[a-fA-F0-9]+");
    }

    private CompletableFuture<Void> processTexturedProfile(TexturedProfile profile, NameInfo info) {
        CompletableFuture<Void> skinFuture = processSkinTexture(profile, info);
        CompletableFuture<Void> capeFuture = processCapeTexture(profile, info);

        return CompletableFuture.allOf(skinFuture, capeFuture)
                .thenRun(() -> {
                    OverlayMessageManger.getInstance().showSuccessMessage(info.base());
                    PlayerArmorStandsClient.LOGGER.info("MojangProvider: Successfully downloaded textures for " + info);
                });
    }

    private CompletableFuture<Void> processSkinTexture(TexturedProfile profile, NameInfo info) {
        return processTexture(
                profile.textures.SKIN,
                info,
                () -> !info.getFeature(SkinProviderFeature.class).getProvider().equals("M"),
                SkinData.class,
                SkinData::new,
                PasManager.getInstance().getSkinDataManager(),
                "processSkinTexture",
                true
        );
    }

    private CompletableFuture<Void> processCapeTexture(TexturedProfile profile, NameInfo info) {
        return processTexture(
                profile.textures.CAPE,
                info,
                () -> !info.getFeature(CapeFeature.class).getProvider().equals("M"),
                CapeData.class,
                CapeData::new,
                PasManager.getInstance().getCapeDataManager(),
                "processCapeTexture",
                false
        );
    }

    private <T extends DataHolder> CompletableFuture<Void> processTexture(
            TexturedProfile.Textures.Texture texture,
            NameInfo info,
            Supplier<Boolean> cancelPredicate,
            Class<T> dataClass,
            Supplier<T> dataFactory,
            AbstractDataRepository<T> repository,
            String name,
            boolean remap
    ) {
        if (cancelPredicate.get()) {
            return CompletableFuture.completedFuture(null);
        }
        PlayerArmorStandsClient.LOGGER.info(name + " called for {}", info);
        if (texture == null || texture.url == null) {
            T data = dataFactory.get();
            data.setStatus(DownloadStatus.COMPLETED);
            repository.store(info, data);
            return CompletableFuture.completedFuture(null);
        }

        Identifier capeLocation = InfoTranslators.getInstance()
                .toIdentifier(dataClass, info);
        String fileName = InfoTranslators.getInstance()
                .toFileName(dataClass, info);
        Path filePath = DiskDataProvider.CACHE_PATH.resolve(fileName + ".png");

        return TextureDownloader.downloadAndRegister(capeLocation, filePath, texture.url, remap)
                .thenAccept(textureId -> {
                    T data = dataFactory.get();
                    data.setTexture(textureId);
                    data.setStatus(DownloadStatus.COMPLETED);
                    repository.store(info, data);
                });
    }

    private boolean isValidProfile(Profile profile) {
        return profile != null && profile.id != null &&
                profile.properties != null && profile.properties.length > 0;
    }

    private boolean isValidTexturedProfile(TexturedProfile profile) {
        return profile != null && profile.textures != null;
    }

    private void doFail(NameInfo info) {
        OverlayMessageManger.getInstance().showFailMessage(info.base());

        // Only touch the data this provider owns: a NameMC skin must survive a failed Mojang cape lookup.
        if (ownsSkin(info)) {
            SkinData skinData = new SkinData();
            skinData.setStatus(DownloadStatus.FAILED);
            PasManager.getInstance().getSkinDataManager().store(info, skinData);
        }

        if (ownsCape(info)) {
            CapeData capeData = new CapeData();
            capeData.setStatus(DownloadStatus.FAILED);
            PasManager.getInstance().getCapeDataManager().store(info, capeData);
        }
    }

    private void invalidateAllData(NameInfo info) {
        if (ownsSkin(info)) PasManager.getInstance().getSkinDataManager().invalidateData(info);
        if (ownsCape(info)) PasManager.getInstance().getCapeDataManager().invalidateData(info);
    }

    private boolean ownsSkin(NameInfo info) {
        return info.getFeature(SkinProviderFeature.class).getProvider().equals(getLiteral());
    }

    private boolean ownsCape(NameInfo info) {
        return info.getFeature(CapeFeature.class).getProvider().equals(getLiteral());
    }

    // Inner classes

    static class Profile {
        public String id;
        public String name;
        public ProfileProperty[] properties;

        static class ProfileProperty {
            public String name;
            public String value;
        }
    }

    static class TexturedProfile {
        public Textures textures;

        static class Textures {
            public Texture SKIN;
            public Texture CAPE;

            static class Texture {
                public String url;
            }
        }
    }
}
