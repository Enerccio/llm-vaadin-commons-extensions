package com.github.enerccio.llmc.extensions.chineselocalization;

import com.github.enerccio.llm.commons.domain.service.ExtensionService;
import com.github.enerccio.llm.commons.domain.service.OsgiService;
import com.github.enerccio.llm.commons.extensions.ApplicationExtension;
import com.github.enerccio.llm.commons.extensions.ExtensionHasLocalization;
import com.github.enerccio.llm.commons.loc.LocalizationBundle;
import org.osgi.framework.Bundle;

import java.util.List;

/**
 * Adds Simplified Chinese to the languages of the UI: the platform's texts ({@link LocalizationBundleZH}) and the
 * formats. There is nothing to do on load or unload: the platform registers the bundle returned by
 * {@link #getLocalizationBundles()} after the extension is loaded and removes it when it is unloaded. The texts of an
 * application in Chinese are that application's own extension, which needs this one for the language to be offered.
 */
public class ChineseLocalizationExtension implements ApplicationExtension, ExtensionHasLocalization {

    @Override
    public void onExtensionLoad(Bundle bundle, OsgiService parentService, ExtensionService extensionService) {
    }

    @Override
    public void onExtensionUnload(Bundle bundle, OsgiService parentService, ExtensionService extensionService) {
    }

    @Override
    public List<LocalizationBundle> getLocalizationBundles() {
        return List.of(new LocalizationBundleZH());
    }
}
