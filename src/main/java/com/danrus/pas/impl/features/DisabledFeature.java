package com.danrus.pas.impl.features;

import com.danrus.pas.api.info.RenameFeature;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@code Name||OFF}: keep this armor stand vanilla and use its name only as a name tag. */
public record DisabledFeature(boolean disabled) implements RenameFeature {

    private static final String FLAG = "OFF";

    // V2 syntax only: the legacy parser matches flags with contains(), which would misfire on display names.
    @Override
    public @Nullable RenameFeature parseFrom(@NotNull String input) {
        return null;
    }

    @Override
    public @Nullable RenameFeature parseToken(@NotNull String token) {
        return token.equals(FLAG) ? new DisabledFeature(true) : null;
    }

    @Override
    public @NotNull String compile() {
        return disabled ? FLAG : "";
    }

    @Override
    public int getPriority() {
        return 0;
    }
}
