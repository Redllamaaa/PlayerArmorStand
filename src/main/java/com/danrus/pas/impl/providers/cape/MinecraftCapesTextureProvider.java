package com.danrus.pas.impl.providers.cape;

import com.danrus.pas.PlayerArmorStandsClient;
import com.danrus.pas.api.DownloadStatus;
import com.danrus.pas.api.data.TextureProvider;
import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.api.reg.InfoTranslators;
import com.danrus.pas.impl.features.CapeFeature;
import com.danrus.pas.impl.holder.CapeData;
import com.danrus.pas.managers.OverlayMessageManger;
import com.danrus.pas.managers.PasManager;
import com.danrus.pas.utils.net.MojangUtils;
import com.danrus.pas.utils.net.RestHelper;
import com.danrus.pas.utils.net.TextureDownloader;
import com.google.gson.Gson;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import static com.danrus.pas.impl.data.common.DiskDataProvider.CACHE_PATH;

public class MinecraftCapesTextureProvider implements TextureProvider{

    private static final String MINECRAFT_CAPES_API_URL="https://api.minecraftcapes.net/profile/";
    private final Gson gson = new Gson();

    @Override
    public CompletableFuture<Void> load(NameInfo info) {
        return MojangUtils.getUUID(info)
                .thenCompose(this::downloadProfile)
                .thenCompose(profile -> processProfile(profile, info))
                .whenComplete((ignored, throwable) -> {
                    if (throwable != null) {
                        doFail(info);
                        PlayerArmorStandsClient.LOGGER.error(
                                "MinecraftCapes provider failed to download for " + info,
                                throwable);
                    }
                });
    }

    private CompletableFuture<Profile> downloadProfile(String uuid){
        return RestHelper.get(MINECRAFT_CAPES_API_URL + uuid).
                thenApply(response -> {
                   Profile profile = gson.fromJson(response, Profile.class);

                   if (profile.cape_url.isEmpty()) {
                       throw new RuntimeException("Invalid profile");
                   }

                   return profile;
                });
    }

    private CompletableFuture<Void> processProfile(Profile profile, NameInfo info) {
        if (!info.getFeature(CapeFeature.class).getProvider().equals("I")) {
            return CompletableFuture.completedFuture(null);
        }
        PlayerArmorStandsClient.LOGGER.info("processCapeTexture called for {}", info);
        if (profile.cape_url.isEmpty()) {
            CapeData data = new CapeData();
            data.setStatus(DownloadStatus.COMPLETED);
            PasManager.getInstance().getCapeDataManager().store(info, data);
            return CompletableFuture.completedFuture(null);
        }

        Identifier capeLocation = InfoTranslators.getInstance()
                .toIdentifier(CapeData.class, info);
        String fileName = InfoTranslators.getInstance()
                .toFileName(CapeData.class, info);
        Path filePath = CACHE_PATH.resolve(fileName + ".png");

        return TextureDownloader.downloadAndRegister(capeLocation, filePath, profile.cape_url, false)
                .thenAccept(textureId -> {
                    CapeData data = new CapeData();
                    data.setTexture(textureId);
                    data.setStatus(DownloadStatus.COMPLETED);
                    PasManager.getInstance().getCapeDataManager().store(info, data);
                });
    }

    @Override
    public String getLiteral() {
        return "I";
    }

    private void doFail(NameInfo info) {
        OverlayMessageManger.getInstance().showFailMessage(info.base());

        CapeData capeData = new CapeData();
        capeData.setStatus(DownloadStatus.FAILED);
        PasManager.getInstance().getCapeDataManager().store(info, capeData);
    }

    private static class Profile {
        String cape_url;
    }
}
