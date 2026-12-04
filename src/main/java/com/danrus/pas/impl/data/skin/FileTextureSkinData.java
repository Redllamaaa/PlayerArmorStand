package com.danrus.pas.impl.data.skin;

import com.danrus.pas.api.data.DataProvider;
import com.danrus.pas.api.DownloadStatus;
import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.api.info.NameInfoLike;
import com.danrus.pas.api.reg.InfoTranslators;
import com.danrus.pas.impl.holder.SkinData;
import com.danrus.pas.managers.PasManager;
import com.danrus.pas.utils.info.NameInfoMap;
import com.danrus.pas.utils.mc.ModUtils;
import com.danrus.pas.utils.texture.TextureUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class FileTextureSkinData implements DataProvider<SkinData> {

    public static final Path SKINS_PATH = ModUtils.getGameDir().resolve("pas/skins");

    private final NameInfoMap<SkinData> cache = new NameInfoMap<>(new ConcurrentHashMap<>());

    private final SkinData DEFAULT = createDataHolder(SkinData.DEFAULT_TEXTURE);

    @Override
    public void clearCache() { cache.clear(); }

    @Override
    public Optional<SkinData> get(NameInfo info) {
        Optional<SkinData> holder = tryToFindHolder(info);
        if (holder.isEmpty()) return holder;

        PasManager.getInstance().getSkinDataManager().store(info, holder.get());
        return holder;
    }

    private Optional<SkinData> tryToFindHolder(NameInfo info) {
        if (cache.containsKey(info)) {
            return Optional.of(cache.get(info));
        }

        if (!info.getDesiredProvider().equals("F")) {
            return Optional.empty();
        }

        if (!isValidName(info.base())) {
            return Optional.empty();
        }

        Path filePath = SKINS_PATH.resolve(info.base() + ".png");
        Identifier textureLocation = InfoTranslators.getInstance().toIdentifier(SkinData.class, info);

        if (filePath.toFile().exists()) {
            Minecraft.getInstance().execute(() -> {
                TextureUtils.registerTexture(filePath, textureLocation, true);
            });
        }

        SkinData data = createDataHolder(textureLocation);
        data.setStatus(DownloadStatus.COMPLETED);
        return Optional.of(data);
    }

    @Override
    public boolean cancelRedownload(NameInfo info) {
        return tryToFindHolder(info).isPresent();
    }

    @Override
    public Optional<SkinData> findFirst(NameInfoLike infoLike) {
        var entry = cache.findFirst(infoLike);
        if (entry.isEmpty() && infoLike instanceof NameInfo info) {
            return get(info);
        }
        return entry.map(Map.Entry::getValue);
    }

    @Override
    public Collection<SkinData> findAll(NameInfoLike infoLike) {
        return cache.findAll(infoLike).values();
    }

    @Override
    public Optional<SkinData> peek(NameInfo info) {
        return cache.findFirst(info).map(Map.Entry::getValue);
    }

    private boolean isValidName(String name) {
        return name != null && !name.isEmpty() && name.length() <= 16 && name.matches("[a-zA-Z0-9_]+");
    }

    @Override
    public boolean deleteAllOf(NameInfoLike info) {
        return false;
    }

    @Override
    public NameInfoMap< SkinData> getAll() {
        return cache;
    }

    @Override
    public void store(NameInfo info, SkinData data) {
    }

    @Override
    public void invalidateData(NameInfoLike infoLike) {
        for (NameInfo info : cache.findAll(infoLike).keySet()) {
            cache.put(info, DEFAULT);
        }
    }

    private SkinData createDataHolder(Identifier texture) {
        SkinData newData = new SkinData();
        newData.setTexture(texture);
        return newData;
    }

    @Override
    public String getName() {
        return "texture_file";
    }
}
