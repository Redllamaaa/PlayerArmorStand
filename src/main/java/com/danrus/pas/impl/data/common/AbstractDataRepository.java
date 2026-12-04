package com.danrus.pas.impl.data.common;

import com.danrus.pas.PlayerArmorStandsClient;
import com.danrus.pas.api.*;
import com.danrus.pas.api.data.*;
import com.danrus.pas.impl.providers.common.AbstractTextureProviderManager;
import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.api.info.NameInfoLike;
import com.danrus.pas.utils.info.NameInfoMap;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;

public abstract class AbstractDataRepository<T extends DataHolder> {

    private final List<DataProvider<T>> sources = new CopyOnWriteArrayList<>();
    private final NameInfoMap<T> cached = new NameInfoMap<>(new ConcurrentHashMap<>());
    protected final T DEFAULT;

    public AbstractDataRepository(){
        prepareSources();
        DEFAULT = createData();
    }

    public void clear() {
        cached.clear();
        sources.forEach(DataProvider::clearCache);
    }

    public void addSource(DataProvider<T> source) {
        sources.add(source);
    }

    public void addSource(DataProvider<T> source, int priority) {
        if (priority < 0) {
            throw new IllegalArgumentException("Priority cannot be negative");
        }
        if (priority >= sources.size()) {
            sources.add(source);
        } else {
            sources.add(priority, source);
        }
    }

    public Optional<T> getData(NameInfo info) {
        // No data means every renderer falls back to the vanilla armor stand.
        if (info.isDisabled()) return Optional.empty();
        if (info.isEmpty()) return Optional.of(DEFAULT);
        T cachedData = cached.get(info);
        if (cachedData != null) return Optional.of(cachedData);
        Optional<T> data = findFirst(info);
        if (data.isPresent()) return data;
        boolean[] created = { false };
        T placeholder = cached.computeIfAbsent(info, k -> {
            created[0] = true;
            T d = createData();
            d.setStatus(DownloadStatus.IN_PROGRESS);
            return d;
        });
        if (created[0]) {
            sources.forEach(source -> source.store(info, placeholder));
            getTextureProvidersManager().download(info);
        }
        return Optional.of(placeholder);
    }

    public Optional<T> findFirst(NameInfoLike info) {
        if (info instanceof NameInfo nameInfo && nameInfo.isDisabled()) return Optional.empty();
        var entry = cached.findFirst(info);
        return entry
                .map(Map.Entry::getValue)
                .or(() -> getFrom(dataProvider -> dataProvider.findFirst(info)));
    }

    public Map<NameInfo, T> findAll(NameInfoLike infoLike) {
        return cached.findAll(infoLike);
    }

    public Optional<T> peek(NameInfo info) {
        Optional<T> cachedVal = cached.findFirst(info).map(Map.Entry::getValue);
        if (cachedVal.isPresent()) return cachedVal;

        for (var source : sources) {
            Optional<T> peeked = source.peek(info);
            if (peeked.isPresent()) return peeked;
        }

        return Optional.empty();
    }

    public boolean cancelRedownload(NameInfo info) {
        for (var source : sources) {
            if (source.cancelRedownload(info)) return true;
        }
        return false;
    }

    private Optional<T> getFrom(Function<DataProvider<T>, Optional<T>> getter) {
        for (DataProvider<T> source : sources) {
            Optional<T> dataFromSource = getter.apply(source);
            if (dataFromSource.isPresent()) {
                return dataFromSource;
            }
        }
        return Optional.empty();
    }

    public void store(NameInfo info, T data) {
        cached.put(info, data);
        sources.forEach(source -> source.store(info, data));
    }

    public void invalidateData(NameInfoLike infoLike) {
        cached.findAll(infoLike).keySet().forEach(info -> {
            cached.put(info, createFailed());
            sources.forEach(source -> source.invalidateData(info));
        });
    }

    public void deleteAllOf(NameInfoLike info) {
        cached.deleteAll(info);
        sources.forEach(source -> {
            if (source.deleteAllOf(info)) {
                PlayerArmorStandsClient.LOGGER.info("Deleted data from source: {} for name info: {}", source.getName(), info);
            }
        });
    }

    public Map<String, DataProvider<T>> getSources() {
        return sources.stream()
                .collect(Collectors.toMap(
                        DataProvider::getName,
                        source -> source,
                        (a, b) -> b,
                        HashMap::new
                ));
    }

    public Set<NameInfo> allNames() {
        Set<NameInfo> keys = new HashSet<>();
        getSources().values().forEach(prvd -> keys.addAll(prvd.getAll().keySet()));
        return keys;
    }

    private T createFailed() {
        T data = createData();
        data.setStatus(DownloadStatus.FAILED);
        return data;
    }

    protected abstract void prepareSources();
    protected abstract T createData();
    protected abstract AbstractTextureProviderManager<?> getTextureProvidersManager();
}
