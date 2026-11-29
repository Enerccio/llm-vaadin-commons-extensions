package com.github.enerccio.llmc.extensions.chineselocalization;

import com.github.enerccio.llm.commons.loc.L;
import com.github.enerccio.llm.commons.loc.Language;
import com.github.enerccio.llm.commons.loc.LocalizationBundleEN;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The Chinese bundle has every key of the platform's {@link L}, with the format placeholders of the English text, so a
 * text is never shown in English and never fails when it is formatted.
 */
class LocalizationBundleZHTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("%[sd]");

    @Test
    void hasEveryKeyAndMatchingPlaceholders() {
        LocalizationBundleZH zh = new LocalizationBundleZH();
        assertEquals(Language.of("zh"), zh.getLanguage());
        LocalizationBundleEN en = new LocalizationBundleEN();
        for (L key : L.values()) {
            String text = zh.getValue(key);
            assertNotNull(text, key.name());
            assertFalse(text.isBlank(), key.name());
            assertEquals(placeholders(en.getValue(key)), placeholders(text), key.name());
        }
    }

    private static List<String> placeholders(String text) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        List<String> found = new ArrayList<>();
        while (matcher.find()) {
            found.add(matcher.group());
        }
        found.sort(String::compareTo);
        return found;
    }
}
