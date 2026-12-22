package com.github.enerccio.llmc.extensions.prompthistory;

import com.flowingcode.vaadin.addons.fontawesome.FontAwesome.Solid;
import com.github.enerccio.llm.commons.bound.SessionPoint;
import com.github.enerccio.llm.commons.domain.service.*;
import com.github.enerccio.llm.commons.extensions.ApplicationExtension;
import com.github.enerccio.llm.commons.extensions.InferenceScopeActions;
import com.github.enerccio.llm.commons.extensions.UserExtensionContainer;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.osgi.framework.Bundle;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Configurable;

import java.util.Set;

import static com.github.enerccio.llmc.extensions.prompthistory.PromptHistoryLocalization.*;
import com.github.enerccio.llm.commons.extensions.ExtensionService;

/**
 * Keeps the last requests sent to the models, with their answers, in the session of each user and shows them in a
 * dialog opened from the panel this extension adds to the user's settings ({@link UserExtensionContainer}). The requests come
 * from an {@link InferenceListener} installed with {@link InferenceSession#addListener}; the history is in the plugin data of
 * the {@link SessionPoint}, in memory only, packed. The requests of an agent are kept per run (its session is made up again at
 * every turn; the few runs that sent a request last, of all users, while the extension is loaded) and shown by the action this extension adds for the agent scope ({@link InferenceScopeActions}), a button where
 * the application shows the run.
 */
@Configurable
public class PromptHistoryExtension implements ApplicationExtension {

    static final String SETTINGS_PANEL = "prompt-history.settings";
    static final String AGENT_ACTION = "prompt-history.agent";

    private final PromptHistory histories = new PromptHistory();

    /** The logger of this extension, its lines go to the extension log (Admin → Extensions → Log). */
    private Logger log;

    /** The session scoped bean: a proxy that resolves to the session of the thread that calls it. */
    @Autowired
    private SessionPoint sessionPoint;

    @Autowired
    private UserExtensionContainer userExtensions;

    @Autowired
    private InferenceScopeActions scopeActions;

    private InferenceListener listener;

    @Override
    public void onExtensionLoad(Bundle bundle, OsgiService parentService, ExtensionService extensionService) {
        log = parentService.createLogger(bundle);

        listener = this::onRequest;
        InferenceSession.addListener(listener);

        userExtensions.register(bundle.getSymbolicName(),
                new UserExtensionContainer.Panel(SETTINGS_PANEL, loc -> T.localized(PROMPT_HISTORY), this::createPanel));
        scopeActions.register(bundle.getSymbolicName(), new InferenceScopeActions.Action(AGENT_ACTION, Set.of(InferenceSession.AGENT),
                loc -> T.localized(PROMPT_HISTORY), Solid.CLOCK_ROTATE_LEFT::create,
                // the run is the one on screen at the moment of the click
                // and only looked at: a run that sent no request gets no history here
                scope -> PromptHistoryDialog.open(() -> histories.agentRun(scope.scope()))));
        log.info("Prompt History loaded");
    }

    @Override
    public void onExtensionUnload(Bundle bundle, OsgiService parentService, ExtensionService extensionService) {
        if (listener != null) {
            InferenceSession.removeListener(listener);
            listener = null;
        }
        // the open settings and consoles drop the panel and the button themselves
        userExtensions.unregister(SETTINGS_PANEL);
        scopeActions.unregister(AGENT_ACTION);
        // the plugin data of a session outlives the extension: no store (a class of this bundle) stays in one
        histories.dispose();
        log.info("Prompt History unloaded");
    }

    /**
     * A request starts, on the thread that started it: the session of the user is found here and the history is kept
     * for the end of the request, which comes on another thread.
     */
    private InferenceListener.Observation onRequest(InferenceListener.Request request) {
        HistoryStore store;
        if (InferenceSession.AGENT.equals(request.kind()) && request.scope() != null) {
            // an agent works in a session of its own that does not outlive a turn of the run: kept by the run
            store = histories.ofAgentRun(request.scope());
        } else {
            try {
                store = histories.of(sessionPoint);
            } catch (Exception e) {
                // a thread that belongs to no session (a background job): there is nobody to show the history to
                log.debug("The request has no session: {}", e.getMessage());
                return null;
            }
        }
        // listed as soon as it starts; the answer is written into the entry as it arrives
        HistoryEntry entry = new HistoryEntry(request, store);
        store.add(entry);
        return new InferenceListener.Observation() {
            @Override
            public void onChunk(InferenceService.ChunkType type, String text) {
                entry.chunk(type, text);
            }

            @Override
            public void onFinish(InferenceListener.Response response) {
                entry.finish(response);
            }
        };
    }

    private VerticalLayout createPanel() {
        Paragraph description = new Paragraph(T.localized(PROMPT_HISTORY_DESCRIPTION).formatted(HistoryStore.LIMIT));
        // the history is looked up when the button is pressed, on the request thread of the user
        Button show = new Button(T.localized(SHOW_PROMPT_HISTORY), event -> {
            try {
                HistoryStore store = histories.of(sessionPoint);
                PromptHistoryDialog.open(() -> store);
            } catch (Exception e) {
                log.warn("Failed to open the prompt history: {}", e.getMessage(), e);
            }
        });
        VerticalLayout layout = new VerticalLayout(description, show);
        layout.setPadding(false);
        return layout;
    }
}
