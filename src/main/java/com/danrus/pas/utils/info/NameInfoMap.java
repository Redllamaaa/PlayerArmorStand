package com.danrus.pas.utils.info;

import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.api.info.NameInfoLike;
import com.danrus.pas.api.info.NameInfoPattern;
import com.google.common.collect.ForwardingMap;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class NameInfoMap<T> extends ForwardingMap<NameInfo, T> {
    private final Map<NameInfo, T> map;

    public NameInfoMap() {
        this.map = new HashMap<>();
    }

    public NameInfoMap(Map<NameInfo, T> backend) {
        this.map = backend;
    }

    public NameInfoMap(NameInfoMap<T> copy) {
        this.map = Map.copyOf(copy);
    }

    @Override
    protected @NotNull Map<NameInfo, T> delegate() {
        return map;
    }

    public @NotNull Optional<Entry<NameInfo, T>> findFirst(@NotNull NameInfoLike query) {
        NameInfoPattern pattern = Objects.requireNonNull(query, "query").toPattern();
        return map.entrySet().stream()
                .filter(e -> pattern.matches(e.getKey()))
                .findFirst();
    }

    public @NotNull Map<NameInfo, T> findAll(@NotNull NameInfoLike query) {
        NameInfoPattern pattern = Objects.requireNonNull(query, "query").toPattern();
        Map<NameInfo, T> result = new LinkedHashMap<>();
        for (Entry<NameInfo, T> entry : map.entrySet()) {
            if (pattern.matches(entry.getKey())) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    public int deleteAll(@NotNull NameInfoLike query) {
        NameInfoPattern pattern = Objects.requireNonNull(query, "query").toPattern();
        int sizeBefore = map.size();
        map.keySet().removeIf(pattern);
        return sizeBefore - map.size();
    }
}
