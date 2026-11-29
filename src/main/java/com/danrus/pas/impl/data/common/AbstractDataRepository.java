package com.danrus.pas.impl.data.common;

import com.danrus.pas.PlayerArmorStandsClient;
import com.danrus.pas.api.*;
import com.danrus.pas.api.data.*;
import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.api.info.NameInfoLike;
import com.danrus.pas.utils.info.NameInfoMap;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;

public abstract class AbstractDataRepository<T extends DataHolder> implements DataRepository<T> {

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

    @Override
    public void addSource(DataProvider<T> source) {
        sources.add(source);
    }

    @Override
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

    @Override
    public Optional<T> getData(NameInfo info) {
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

    @Override
    public Optional<T> findFirst(NameInfoLike info) {
        var entry = cached.findFirst(info);
        return entry
                .map(Map.Entry::getValue)
                .or(() -> getFrom(dataProvider -> dataProvider.findFirst(info)));
    }

    @Override
    public Map<NameInfo, T> findAll(NameInfoLike infoLike) {
        return cached.findAll(infoLike);
    }

    @Override
    public Optional<T> peek(NameInfo info) {
        Optional<T> cachedVal = cached.findFirst(info).map(Map.Entry::getValue);
        if (cachedVal.isPresent()) return cachedVal;

        for (var source : sources) {
            Optional<T> peeked = source.peek(info);
            if (peeked.isPresent()) return peeked;
        }

        return Optional.empty();
    }

    @Override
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

    @Override
    public void store(NameInfo info, T data) {
        cached.put(info, data);
        sources.forEach(source -> source.store(info, data));
    }

    @Override
    public void invalidateData(NameInfoLike infoLike) {
        cached.findAll(infoLike).keySet().forEach(info -> {
            cached.put(info, createFailed());
            sources.forEach(source -> source.invalidateData(info));
        });
    }

    @Override
    @Nullable
    public DataProvider<T> getSource(String key) {
        return sources.stream()
                .filter(source -> source.getName().equals(key))
                .findFirst()
                .orElse(null);
    }

    @Override
    public void deleteAllOf(NameInfoLike info) {
        cached.deleteAll(info);
        sources.forEach(source -> {
            if (source.deleteAllOf(info)) {
                PlayerArmorStandsClient.LOGGER.info("Deleted data from source: {} for name info: {}", source.getName(), info);
            }
        });
    }

    @Override
    public Map<String, DataProvider<T>> getSources() {
        return sources.stream()
                .collect(Collectors.toMap(
                        DataProvider::getName,
                        source -> source,
                        (a, b) -> b,
                        HashMap::new
                ));
    }

    @Override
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
    protected abstract TextureProvidersManager getTextureProvidersManager();
}
