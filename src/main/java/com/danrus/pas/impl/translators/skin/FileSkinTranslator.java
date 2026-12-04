package com.danrus.pas.impl.translators.skin;

import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.impl.features.SkinProviderFeature;
import com.danrus.pas.impl.translators.common.AbstractSimpleTranslator;

public class FileSkinTranslator extends AbstractSimpleTranslator {
    @Override
    protected String getLiteral() {
        return "F";
    }

    @Override
    protected String getPrefix() {
        return "randomfile";
    }

    @Override
    protected String getSuffix() {
        return "";
    }

    @Override
    public boolean shouldEncode() {
        return false;
    }

    @Override
    protected String getName(NameInfo info) {
        return info.base();
    }

    @Override
    protected String getProvider(NameInfo info) {
        return info.getFeature(SkinProviderFeature.class).getProvider();
    }
}
