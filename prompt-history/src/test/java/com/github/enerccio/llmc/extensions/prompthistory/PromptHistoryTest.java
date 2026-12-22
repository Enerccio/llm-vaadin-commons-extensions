package com.github.enerccio.llmc.extensions.prompthistory;

import com.github.enerccio.llm.commons.domain.service.InferenceListener.Message;
import com.github.enerccio.llm.commons.domain.service.InferenceListener.Request;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Where the histories are kept and what is left of them when the extension is unloaded. */
class PromptHistoryTest {

    private static HistoryEntry entry(HistoryStore store) {
        return new HistoryEntry(new Request(Instant.now(), "agent", "run", "My AI", "model-1", null,
                List.of(new Message("USER", "Hello.", 0, List.of()))), store);
    }

    @Test
    void aSessionHasOneStoreAndAValueOfAnotherLoadIsReplaced() {
        PromptHistory histories = new PromptHistory();
        Map<String, Object> session = new ConcurrentHashMap<>();

        HistoryStore store = histories.of(session);
        assertSame(store, histories.of(session));
        assertSame(store, session.get(PromptHistory.KEY));

        Map<String, Object> old = new ConcurrentHashMap<>(Map.of(PromptHistory.KEY, "a store of a class that is gone"));
        assertSame(histories.of(old), old.get(PromptHistory.KEY));
    }

    @Test
    void unloadingLeavesNothingInTheSessionsAndClosesTheDialogs() {
        PromptHistory histories = new PromptHistory();
        Map<String, Object> anna = new ConcurrentHashMap<>(Map.of("another.plugin", "kept"));
        Map<String, Object> boris = new ConcurrentHashMap<>();
        HistoryStore ofAnna = histories.of(anna);
        HistoryStore ofBoris = histories.of(boris);
        HistoryStore ofRun = histories.ofAgentRun("run-1");
        ofAnna.add(entry(ofAnna));
        ofRun.add(entry(ofRun));
        AtomicInteger closed = new AtomicInteger();
        AtomicInteger told = new AtomicInteger();
        ofAnna.addCloser(closed::incrementAndGet);
        ofAnna.addListener(told::incrementAndGet);
        ofRun.addCloser(closed::incrementAndGet);

        histories.dispose();

        assertEquals(Map.of("another.plugin", "kept"), anna);
        assertTrue(boris.isEmpty());
        assertNull(histories.agentRun("run-1"));
        assertTrue(ofAnna.entries().isEmpty());
        assertTrue(ofBoris.disposed());
        assertTrue(ofRun.entries().isEmpty());
        assertEquals(2, closed.get());

        // a request that started before the unload ends after it: nothing is listed and nobody is told
        ofAnna.add(entry(ofAnna));
        ofAnna.changed();
        assertTrue(ofAnna.entries().isEmpty());
        assertEquals(0, told.get());
        // and one that starts on another thread during the unload puts nothing into a session
        assertTrue(histories.of(anna).disposed());
        assertFalse(anna.containsKey(PromptHistory.KEY));
        assertTrue(histories.ofAgentRun("run-2").disposed());
        assertNull(histories.agentRun("run-2"));
    }

    @Test
    void lookingAtARunMakesNoHistoryAndEvictsNone() {
        PromptHistory histories = new PromptHistory();
        HistoryStore first = histories.ofAgentRun("run-0");
        for (int i = 1; i < PromptHistory.AGENT_RUNS; i++) {
            histories.ofAgentRun("run-" + i);
        }

        // the button is pressed on many runs that sent nothing, and on the newest one
        for (int i = 0; i < PromptHistory.AGENT_RUNS * 3; i++) {
            assertNull(histories.agentRun("idle-" + i));
            assertNotNull(histories.agentRun("run-" + (PromptHistory.AGENT_RUNS - 1)));
        }
        assertNull(histories.agentRun(null));

        assertSame(first, histories.agentRun("run-0"));
        assertFalse(first.disposed());
    }

    @Test
    void theRunsThatSentARequestLastAreKept() {
        PromptHistory histories = new PromptHistory();
        HistoryStore first = histories.ofAgentRun("run-0");
        HistoryStore second = histories.ofAgentRun("run-1");
        for (int i = 2; i < PromptHistory.AGENT_RUNS; i++) {
            histories.ofAgentRun("run-" + i);
        }
        // the oldest run sends again, then a new run starts: the second oldest gives way
        assertSame(first, histories.ofAgentRun("run-0"));
        histories.ofAgentRun("run-new");

        assertSame(first, histories.agentRun("run-0"));
        assertNull(histories.agentRun("run-1"));
        assertTrue(second.disposed());
        assertNotNull(histories.agentRun("run-new"));
    }
}
