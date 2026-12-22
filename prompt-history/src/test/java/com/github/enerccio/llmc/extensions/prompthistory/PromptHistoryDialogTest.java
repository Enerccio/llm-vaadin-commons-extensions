package com.github.enerccio.llmc.extensions.prompthistory;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class PromptHistoryDialogTest {

    private static final Instant NOON = Instant.parse("2026-03-05T12:00:00Z");

    @Test
    void datesAreInTheLocaleOfTheUserAndTheTimeZoneOfTheBrowser() {
        DateTimeFormatter german = PromptHistoryDialog.dates(Locale.GERMANY, "Asia/Tokyo");
        assertEquals(Locale.GERMANY, german.getLocale());
        assertEquals(ZoneId.of("Asia/Tokyo"), german.getZone());
        String text = german.format(NOON);
        assertTrue(text.startsWith("05.03.2026"), text);
        assertTrue(text.contains("21:00:00"), text);

        assertNotEquals(text, PromptHistoryDialog.dates(Locale.US, "America/New_York").format(NOON));
    }

    @Test
    void withoutATimeZoneOfTheBrowserTheServersIsUsed() {
        assertEquals(ZoneId.systemDefault(), PromptHistoryDialog.dates(Locale.GERMANY, null).getZone());
        assertEquals(ZoneId.systemDefault(), PromptHistoryDialog.dates(Locale.GERMANY, " ").getZone());
        assertEquals(ZoneId.systemDefault(), PromptHistoryDialog.dates(Locale.GERMANY, "Nowhere/Atlantis").getZone());
        assertEquals(Locale.getDefault(), PromptHistoryDialog.dates(null, null).getLocale());
    }
}
