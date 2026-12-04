package com.danrus.pas.impl.data.common;

import com.danrus.pas.api.*;
import com.danrus.pas.api.data.DataHolder;
import com.danrus.pas.api.data.DataProvider;
import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.api.info.NameInfoLike;
import com.danrus.pas.api.reg.InfoTranslators;
import com.danrus.pas.config.PasConfig;
import com.danrus.pas.utils.files.FilesAges;
import com.danrus.pas.utils.info.NameInfoMap;
import com.danrus.pas.utils.mc.ModUtils;
import com.danrus.pas.utils.texture.TextureUtils;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class DiskDataProvider<T extends DataHolder> implements DataProvider<T> {

    public static final Path CACHE_PATH = ModUtils.getGameDir().resolve("cache/pas");
    public static final FilesAges AGES = new FilesAges(CACHE_PATH.resolve("files_ages.json"));

    private final NameInfoMap<T> cache = new NameInfoMap<>(new ConcurrentHashMap<>());

    private final String name;
    private final Class<? extends DataHolder> holderClass;
    private final Supplier<T> holderFactory;
    private final Supplier<AbstractDataRepository<T>> dataManager;
    private final boolean processSkin;
    private final Predicate<NameInfo> getFilter;

    public DiskDataProvider(
            String name,
            Class<? extends DataHolder> holderClass,
            Supplier<T> holderFactory,
            Supplier<AbstractDataRepository<T>> dataManager,
            boolean processSkin,
            Predicate<NameInfo> getFilter) {
        this.name = name;
        this.holderClass = holderClass;
        this.holderFactory = holderFactory;
        this.dataManager = dataManager;
        this.processSkin = processSkin;
        this.getFilter = getFilter;
        if (!CACHE_PATH.toFile().exists()) {
            CACHE_PATH.toFile().mkdirs();
        }
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public void clearCache() { cache.clear(); }

    @Override
    public Optional<T> get(NameInfo info) {
        if (getFilter != null && !getFilter.test(info)) {
            return Optional.empty();
        }
        String fileName = InfoTranslators.getInstance()
                .toFileName(holderClass, info) + ".png";
        Path filePath = CACHE_PATH.resolve(fileName);

        if (!filePath.toFile().exists()) {
            return Optional.empty();
        }

        if (AGES.isExpired(fileName, FilesAges.millisFromSkinReloadTime(PasConfig.getInstance().getSkinReloadTime()))) {
            filePath.toFile().delete();
            cache.remove(info);
            return Optional.empty();
        }

        Identifier texture = InfoTranslators.getInstance().toIdentifier(holderClass, info);

        TextureUtils.registerTexture(filePath, texture, processSkin);

        T data = holderFactory.get();
        data.setTexture(texture);
        data.setStatus(DownloadStatus.COMPLETED);

        cache.put(info, data);

        dataManager.get().store(info, data);
        return Optional.of(data);
    }

    @Override
    public Optional<T> findFirst(NameInfoLike infoLike) {
        var entry = cache.findFirst(infoLike);
        if (entry.isEmpty() && infoLike instanceof NameInfo info) {
            return get(info);
        }
        return entry.map(Map.Entry::getValue);
    }

    @Override
    public Collection<T> findAll(NameInfoLike infoLike) {
        return cache.findAll(infoLike).values();
    }

    @Override
    public Optional<T> peek(NameInfo info) {
        return cache.findFirst(info).map(Map.Entry::getValue);
    }

    @Override
    public boolean deleteAllOf(NameInfoLike infoLike) {
        forEachLike(infoLike, info -> {
            String fileName = InfoTranslators.getInstance()
                    .toFileName(holderClass, info);
            Path filePath = CACHE_PATH.resolve(fileName + ".png");

            boolean deleted = false;
            if (filePath.toFile().exists()) {
                deleted = filePath.toFile().delete();
            }

            if (deleted) {
                cache.remove(info);
                AGES.remove(fileName);
            }
        });
        return true;
    }

    @Override
    public NameInfoMap<T> getAll() {
        return new NameInfoMap<>(cache);
    }

    @Override
    public void store(NameInfo info, T data) {
        // NO-OP - disk provider only reads from cache
    }

    @Override
    public void invalidateData(NameInfoLike infoLike) {
        forEachLike(infoLike, info -> {
            String fileName = InfoTranslators.getInstance()
                    .toFileName(holderClass, info) + ".png";
            Path filePath = CACHE_PATH.resolve(fileName);

            if (filePath.toFile().exists()) {
                filePath.toFile().delete();
            }
            cache.put(info, createInvalid());
        });
    }

    private void forEachLike(NameInfoLike infoLike, Consumer<NameInfo> consumer) {
        for (NameInfo info : cache.findAll(infoLike).keySet()) {
            consumer.accept(info);
        }
    }

    private T createInvalid() {
        T data = holderFactory.get();
        data.setStatus(DownloadStatus.INVALID);
        return data;
    }

}
