package com.danrus.pas;

import com.danrus.pas.api.reg.FeatureRegistry;
import com.danrus.pas.api.reg.InfoTranslators;
import com.danrus.pas.config.PasConfig;
import com.danrus.pas.impl.features.*;
import com.danrus.pas.impl.holder.CapeData;
import com.danrus.pas.impl.holder.SkinData;
import com.danrus.pas.impl.translators.cape.MinecraftCapesTranslator;
import com.danrus.pas.impl.translators.cape.MojangCapeTranslator;
import com.danrus.pas.impl.translators.cape.NamemcCapeTranslator;
import com.danrus.pas.impl.translators.skin.FileSkinTranslator;
import com.danrus.pas.impl.translators.skin.MojangSkinTranslator;
import com.danrus.pas.impl.translators.skin.NamemcSkinTranslator;
import com.danrus.pas.managers.PasManager;
import com.danrus.pas.render.armorstand.PlayerArmorStandModel;
import com.danrus.pas.render.common.PasRenderer;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PlayerArmorStandsClient {
    public static final Logger LOGGER = LoggerFactory.getLogger("PlayerArmorStands");
    public static final String MOD_ID = "pas";
    public static final String[] RPS = new String[]{"3d_items_with_head", "3d_items_player_like"};
    public static final String DEFAULT_RP = RPS[0];

    public static void initialize() {
        PasManager.getInstance();
        FeatureRegistry features = FeatureRegistry.getInstance();
        features.register(new OverlayFeature("", 100));
        features.register(new CapeFeature(false, "M", ""));
        features.register(new SkinProviderFeature("M"));
        features.register(new SlimFeature(false));
        features.register(new DisplayNameFeature(false, ""));
        features.register(new DisabledFeature(false));

        InfoTranslators translator = InfoTranslators.getInstance();
        translator.register(SkinData.class, new NamemcSkinTranslator());
        translator.register(SkinData.class, new MojangSkinTranslator());
        translator.register(SkinData.class, new FileSkinTranslator());
        translator.register(CapeData.class, new NamemcCapeTranslator());
        translator.register(CapeData.class, new MojangCapeTranslator());
        translator.register(CapeData.class, new MinecraftCapesTranslator());

        PasConfig.init();
    }
}
