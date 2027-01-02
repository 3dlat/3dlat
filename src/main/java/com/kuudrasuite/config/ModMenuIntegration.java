package com.kuudrasuite.config;

import com.kuudrasuite.KuudraSuiteClient;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Lets Mod Menu open the 3dlat menu. */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public com.terraformersmc.modmenu.api.ConfigScreenFactory<?> getModConfigScreenFactory() {
        return KuudraSuiteClient::menu;
    }
}
