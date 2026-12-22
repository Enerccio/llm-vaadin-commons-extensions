package com.github.enerccio.llmc.extensions.anthropic;

import com.github.enerccio.llm.commons.domain.model.impl.ExtensionAI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Reading the settings the AI dialog stored.
 */
class AnthropicSettingsTest {

    private static ExtensionAI ai() {
        ExtensionAI ai = new ExtensionAI();
        ai.setExtensionId(AnthropicFactory.EXTENSION_ID);
        return ai;
    }

    @Test
    void emptySettingsHaveTheDefaults() {
        AnthropicSettings settings = AnthropicSettings.of(ai(), key -> key);

        assertEquals("", settings.apiKey());
        assertEquals("", settings.model());
        assertEquals("", settings.baseUrl());
        assertEquals(AnthropicSettings.DEFAULT_TIMEOUT_SECONDS, settings.timeoutSeconds());
        assertEquals(AnthropicSettings.DEFAULT_MAX_RETRIES, settings.maxRetries());
        assertEquals(AnthropicSettings.PromptCache.FIVE_MINUTES, settings.promptCache());
    }

    @Test
    void promptCacheIsReadAndAnUnknownValueIsTheDefault() {
        ExtensionAI ai = ai();
        ai.getSettings().addProperty("promptCache", "1h");
        assertEquals(AnthropicSettings.PromptCache.ONE_HOUR, AnthropicSettings.of(ai, key -> key).promptCache());
        ai.getSettings().addProperty("promptCache", "off");
        assertEquals(AnthropicSettings.PromptCache.OFF, AnthropicSettings.of(ai, key -> key).promptCache());
        ai.getSettings().addProperty("promptCache", "forever");
        assertEquals(AnthropicSettings.DEFAULT_PROMPT_CACHE, AnthropicSettings.of(ai, key -> key).promptCache());
    }

    @Test
    void storedValuesAreRead() {
        ExtensionAI ai = ai();
        ai.getSettings().addProperty("apiKey", "enc:secret");
        ai.getSettings().addProperty("model", " claude-opus-5-5 ");
        ai.getSettings().addProperty("baseUrl", " https://proxy.example/ ");
        ai.getSettings().addProperty("requestTimeoutSeconds", 60);
        ai.getSettings().addProperty("maxRetries", 4);

        AnthropicSettings settings = AnthropicSettings.of(ai, key -> key.replace("enc:", ""));

        assertEquals("secret", settings.apiKey());
        assertEquals("claude-opus-5-5", settings.model());
        assertEquals("https://proxy.example/", settings.baseUrl());
        assertEquals(60, settings.timeoutSeconds());
        assertEquals(4, settings.maxRetries());
    }

    @Test
    void keyThatCannotBeDecryptedIsEmpty() {
        ExtensionAI ai = ai();
        ai.getSettings().addProperty("apiKey", "enc:from-another-installation");

        assertEquals("", AnthropicSettings.of(ai, key -> null).apiKey());
    }

    @Test
    void nonsenseNumbersFallBackToTheDefaults() {
        ExtensionAI ai = ai();
        ai.getSettings().addProperty("requestTimeoutSeconds", -5);
        ai.getSettings().addProperty("maxRetries", "many");

        AnthropicSettings settings = AnthropicSettings.of(ai, key -> key);

        assertEquals(AnthropicSettings.DEFAULT_TIMEOUT_SECONDS, settings.timeoutSeconds());
        assertEquals(AnthropicSettings.DEFAULT_MAX_RETRIES, settings.maxRetries());
    }

    @Test
    void retriesStayBetweenNoneAndTheMost() {
        ExtensionAI ai = ai();
        ai.getSettings().addProperty("maxRetries", 1000000);
        assertEquals(AnthropicSettings.MOST_RETRIES, AnthropicSettings.of(ai, key -> key).maxRetries());

        ai.getSettings().addProperty("maxRetries", -3);
        assertEquals(0, AnthropicSettings.of(ai, key -> key).maxRetries());
    }
}
