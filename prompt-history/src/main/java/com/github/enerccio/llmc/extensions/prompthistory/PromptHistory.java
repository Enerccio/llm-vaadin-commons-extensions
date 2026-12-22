package com.github.enerccio.llmc.extensions.prompthistory;

import com.github.enerccio.llm.commons.bound.SessionPoint;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the histories are: the one of a browser session is in the plugin data of its {@link SessionPoint}, the ones of
 * the runs of agents (which have sessions of their own that are made up again at every turn of the run) are kept here,
 * the few runs that sent a request last, of all users together, for as long as the extension is loaded.
 * <p>
 * The plugin data of a session outlives the extension, so the sessions that got a store are remembered (weakly: a
 * session that ends is forgotten) and {@link #dispose()} takes the stores out of them when the extension is unloaded.
 */
final class PromptHistory {

    static final String KEY = "com.github.enerccio.llmc.extensions.prompthistory.history";

    /** How many runs of agents keep their history. */
    static final int AGENT_RUNS = 10;

    /** The runs of agents by their id, the one that sent a request last at the end. */
    private final Map<String, HistoryStore> agentRuns = new LinkedHashMap<>();

    /** The plugin data (a map of the platform, no class of this plugin) of the sessions that have a store. */
    private final List<WeakReference<Map<String, Object>>> sessions = new ArrayList<>();

    private boolean disposed;

    /**
     * The history of the session; call it where the session is reachable, the store can then be used from any thread.
     * A value left under the key by another load of this plugin is of a class that is gone with it: it is replaced.
     */
    HistoryStore of(SessionPoint session) {
        return of(session.getPluginData());
    }

    HistoryStore of(Map<String, Object> pluginData) {
        while (true) {
            Object kept = pluginData.get(KEY);
            if (kept instanceof HistoryStore store) {
                return store;
            }
            if (kept != null) {
                pluginData.remove(KEY, kept);
            }
            HistoryStore created = new HistoryStore();
            synchronized (sessions) {
                if (disposed) {
                    // unloading: nothing of this plugin is put into a session any more
                    created.dispose();
                    return created;
                }
                if (pluginData.putIfAbsent(KEY, created) == null) {
                    sessions.removeIf(reference -> reference.get() == null);
                    sessions.add(new WeakReference<>(pluginData));
                    return created;
                }
            }
        }
    }

    /**
     * The history of a run of an agent that sends a request, made when the run sends its first; of the runs the
     * {@link #AGENT_RUNS} that sent a request last are kept.
     *
     * @param scope the scope of the {@code agent} kind of work: the id of the run
     */
    HistoryStore ofAgentRun(String scope) {
        synchronized (agentRuns) {
            HistoryStore store = agentRuns.remove(scope);
            if (store == null) {
                store = new HistoryStore();
                if (disposed()) {
                    store.dispose();
                    return store;
                }
            }
            agentRuns.put(scope, store);
            var eldest = agentRuns.values().iterator();
            while (agentRuns.size() > AGENT_RUNS) {
                eldest.next().dispose();
                eldest.remove();
            }
            return store;
        }
    }

    /** The history of a run of an agent to look at: null when the run has none, nothing is made or reordered. */
    HistoryStore agentRun(String scope) {
        synchronized (agentRuns) {
            return scope == null ? null : agentRuns.get(scope);
        }
    }

    private boolean disposed() {
        synchronized (sessions) {
            return disposed;
        }
    }

    /**
     * The extension is unloaded: every store is taken out of its session and emptied, and the dialogs that show one are
     * closed, so no session keeps an object of this plugin.
     */
    void dispose() {
        List<HistoryStore> stores = new ArrayList<>();
        synchronized (sessions) {
            disposed = true;
            for (WeakReference<Map<String, Object>> reference : sessions) {
                Map<String, Object> pluginData = reference.get();
                if (pluginData != null && pluginData.remove(KEY) instanceof HistoryStore store) {
                    stores.add(store);
                }
            }
            sessions.clear();
        }
        synchronized (agentRuns) {
            stores.addAll(agentRuns.values());
            agentRuns.clear();
        }
        stores.forEach(HistoryStore::dispose);
    }
}
