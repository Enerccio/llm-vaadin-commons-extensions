package com.github.enerccio.llmc.extensions.prompthistory;

import com.github.enerccio.llm.commons.ui.dialogs.PromptDescriptor;
import com.github.enerccio.llm.commons.ui.dialogs.PromptViewerDialog;
import com.vaadin.flow.component.button.Button;
import com.github.enerccio.llm.commons.domain.service.InferenceListener.FunctionCall;
import com.github.enerccio.llm.commons.domain.service.InferenceListener.Message;
import com.github.enerccio.llm.commons.domain.service.InferenceListener.Outcome;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.page.ExtendedClientDetails;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static com.github.enerccio.llmc.extensions.prompthistory.PromptHistoryLocalization.*;

/**
 * The requests of a session, newest first, in the platform's {@link PromptViewerDialog}: a list with the date, the model, the type, the
 * state and the duration of each, and under it what was sent, what the model thought and what it answered for the one selected. A
 * request that still runs is in the list and its answer grows as the model writes it. The requests are unpacked here, when they are
 * shown (the request is a stable section: unpacked once per entry).
 * <p>
 * The dates are written in the locale of the user's language (the one the platform gives the page) and in the time zone of the
 * browser, in the server's while the browser has not told its own.
 */
final class PromptHistoryDialog {

    private PromptHistoryDialog() {
    }

    private static final HistoryStore NONE = new HistoryStore();

    static {
        NONE.dispose();
    }

    /**
     * @param history the store to show, asked again at every refresh; null while there is none (a run of an agent that has sent no
     *                request yet), which shows an empty list
     */
    static void open(Supplier<HistoryStore> history) {
        Supplier<HistoryStore> current = () -> {
            HistoryStore found = history.get();
            return found == null ? NONE : found;
        };
        UI ui = UI.getCurrent();
        DateTimeFormatter dates = dates(ui == null ? null : ui.getLocale(), browserTimeZone(ui));
        PromptDescriptor<HistoryEntry> descriptor = PromptDescriptor.<HistoryEntry>titled(T.localized(PROMPT_HISTORY))
                .column(T.localized(DATE), entry -> dates.format(entry.startedAt()))
                .growColumn(T.localized(MODEL), PromptHistoryDialog::modelName)
                .column(T.localized(REQUEST_TYPE), entry -> kindName(entry.kind()))
                .column(T.localized(STATUS), entry -> statusName(entry.outcome()))
                .column(T.localized(DURATION), entry -> entry.running() ? "" : duration(entry.millis()))
                .stableSection(T.localized(REQUEST), entry -> formatRequest(entry.messages()))
                .section(T.localized(REASONING), entry -> {
                    String reasoning = entry.answer().reasoning();
                    return reasoning == null ? "" : reasoning;
                })
                .section(T.localized(RESPONSE), entry -> formatAnswer(entry.answer()))
                // the answer is what one comes for after picking a request
                .selected(2)
                .emptyText(T.localized(NO_REQUESTS_YET));
        PromptViewerDialog<HistoryEntry> dialog = new PromptViewerDialog<>(descriptor, () -> current.get().entries());
        dialog.getFooter().add(new Button(T.localized(REFRESH), event -> dialog.refresh()),
                new Button(T.localized(CLEAR), event -> {
                    current.get().clear();
                    dialog.refresh();
                }),
                new Button(T.localized(CLOSE), event -> dialog.close()));
        // told when a request starts, writes or ends, from the thread of the request; closed when the store is given up (the
        // extension is unloaded), so the dialog keeps the store only while it is open
        Runnable changed = dialog::refreshFromAnyThread;
        Runnable close = () -> dialog.getUI().ifPresent(owner -> owner.access(dialog::close));
        HistoryStore[] listened = new HistoryStore[1];
        dialog.addAttachListener(event -> {
            HistoryStore found = history.get();
            // nothing to hear from while there is no history: Refresh looks for it again
            if (found != null && !found.disposed()) {
                listened[0] = found;
                found.addListener(changed);
                found.addCloser(close);
            }
        });
        dialog.addDetachListener(event -> {
            if (listened[0] != null) {
                listened[0].removeListener(changed);
                listened[0].removeCloser(close);
                listened[0] = null;
            }
        });
        dialog.open();
    }

    /**
     * The format of the dates of the list.
     *
     * @param locale   the locale of the user's language; null for the default of the server
     * @param timeZone the time zone of the browser ({@code Europe/Prague}); null, blank or unknown for the zone of the server
     */
    static DateTimeFormatter dates(Locale locale, String timeZone) {
        ZoneId zone = ZoneId.systemDefault();
        if (timeZone != null && !timeZone.isBlank()) {
            try {
                zone = ZoneId.of(timeZone.strip());
            } catch (DateTimeException e) {
                // a zone this Java does not know: the server's
            }
        }
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale == null ? Locale.getDefault() : locale)
                .withZone(zone);
    }

    /** The time zone the browser told, null when it has not (yet). */
    private static String browserTimeZone(UI ui) {
        if (ui == null) {
            return null;
        }
        ExtendedClientDetails details = ui.getPage().getExtendedClientDetails();
        return details == null ? null : details.getTimeZoneId();
    }

    static String formatRequest(List<Message> messages) {
        StringBuilder text = new StringBuilder();
        for (Message message : messages) {
            if (!text.isEmpty()) {
                text.append("\n\n");
            }
            text.append('[').append(message.role()).append("]\n");
            if (message.content() != null) {
                text.append(message.content().strip());
            }
            if (message.attachments() > 0) {
                text.append('\n').append(T.localized(ATTACHMENTS).formatted(message.attachments()));
            }
            if (message.calls() != null) {
                for (FunctionCall call : message.calls()) {
                    text.append("\n-> ").append(call.name()).append(' ').append(call.arguments());
                }
            }
        }
        return text.toString();
    }

    static String formatAnswer(HistoryEntry.Answer answer) {
        StringBuilder text = new StringBuilder(answer.text() == null ? "" : answer.text());
        if (!answer.calls().isEmpty()) {
            text.append("\n\n[").append(T.localized(FUNCTION_CALLS)).append("]");
            for (FunctionCall call : answer.calls()) {
                text.append("\n-> ").append(call.name()).append(' ').append(call.arguments());
                if (call.result() == null) {
                    text.append("\n   (").append(T.localized(NOT_RUN)).append(')');
                } else {
                    text.append("\n   ").append(call.failed() ? "(" + T.localized(FAILED_CALL) + ") " : "").append(call.result());
                }
            }
        }
        if (answer.error() != null) {
            text.append("\n\n").append(T.localized(ERROR).formatted(answer.error()));
        }
        return text.toString();
    }

    static String modelName(HistoryEntry entry) {
        String ai = entry.aiName();
        String model = entry.model();
        if (model == null || model.isBlank() || model.equals(ai)) {
            return ai == null ? "" : ai;
        }
        return ai == null || ai.isBlank() ? model : ai + " (" + model + ")";
    }

    static String kindName(String kind) {
        return kind == null || kind.isBlank() ? T.localized(OTHER) : kind;
    }

    static String statusName(Outcome outcome) {
        if (outcome == null) {
            return T.localized(RUNNING);
        }
        return switch (outcome) {
            case COMPLETED -> T.localized(COMPLETED);
            case CANCELLED -> T.localized(CANCELLED);
            case FAILED -> T.localized(FAILED);
        };
    }

    static String duration(long millis) {
        return millis < 1000 ? millis + " ms" : "%.1f s".formatted(millis / 1000.0);
    }
}
