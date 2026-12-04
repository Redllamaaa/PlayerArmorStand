package com.danrus.pas.impl.data.cape;

import com.danrus.pas.impl.data.common.AbstractDataRepository;
import com.danrus.pas.impl.data.common.AbstractClientLevelDataProvider;
import com.danrus.pas.impl.holder.CapeData;
import com.danrus.pas.managers.PasManager;
import com.danrus.pas.utils.mc.ModUtils;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class ClientLevelCapeData extends AbstractClientLevelDataProvider<CapeData> {

    @Override
    protected @Nullable Identifier getTexture(AbstractClientPlayer player) {
        return ModUtils.getPlayerCapeTextureSafe(player);
    }

    @Override
    protected CapeData createDataHolder() {
        return new CapeData();
    }

    @Override
    protected AbstractDataRepository<CapeData> getDataManager() {
        return PasManager.getInstance().getCapeDataManager();
    }
}
