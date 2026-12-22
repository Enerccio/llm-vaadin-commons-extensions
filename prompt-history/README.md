# Prompt History

Keeps the last requests sent to the models in your session, with the answers and the reasoning, so you can see what the
model was really asked.

Adds a panel **Prompt history** to the extension settings of the user (the platform's `UserExtensionContainer`). Its button **Show prompt history** opens a dialog with
the last 20 requests of your session, newest first: the **date**, the **model** (the name of the AI and the model id) and
the **type of request** of each - the kind of work the application or a plugin names (`agent`, `help`, ...) - with its
status and duration.
Choose a request to read, in tabs, **Request** (every message that was sent, under its role), **Reasoning** (what the model
thought, when the provider sent it) and **Response** (the answer, the functions the model called, the error of a failed
request). *Refresh* reloads the list, *Clear* empties it.

## Usage

Nothing to configure. Install the extension (see [Installing](../README.md#installing)) and open the dialog from the
settings.

The same dialog is opened for an agent by the **Prompt history** button the application shows with a run (for example in
the footer of its console), with the requests of the run that is shown.

Notes:

- A request is listed as soon as it is sent, marked *Running*, and its answer and reasoning grow in the dialog as the
  model writes them.
- Every kind of request is kept. The point is to see what the application, a plugin or a command really sent.
- The history is in memory, in your session, and packed (gzip) when a request ends, unpacked only when the dialog shows it.
  It is gone when you log out or the server restarts, and nothing is saved to the database. Each browser session has its
  own list of the 20 newest requests.
- Requests of agents are not in the list of the session: an agent works in a session of its own, made up again at every
  turn of the run, so they are kept per run (the 20 newest of a run) and shown by the console of the run. The server
  keeps the histories of the 10 runs that sent a request last, of all users together: the history of a run does not end
  with the logout of its user, it is gone when 10 other runs have sent requests after it, when the extension is unloaded
  or updated, or when the server restarts. A run without a history (it sent no request, or its history is gone) shows an
  empty list.
- The dates are written in the format of your language and in the time zone of your browser (in the server's while the
  browser has not told its own).
- Everything is shown as it was sent, the user's texts included: do not open the dialog on a shared screen.

## For developers

The plugin installs an `InferenceListener` with `InferenceSession.addListener`: `onRequest` is called on the thread that
starts the request, where the session of the user can be reached, and returns the `Observation` that gets the pieces of
the answer (`onChunk`) and the end (`onFinish`) on whatever thread the provider works on. The history of a session is in
`SessionPoint.getPluginData()`, the free per-session map for extensions, which outlives the extension: `PromptHistory`
remembers the sessions that got a store (weakly) and on unload takes the stores out of them, empties them and closes the
dialogs that show one, so no session keeps a class of the bundle. The histories of the runs of agents are in the
extension itself (`PromptHistory.ofAgentRun` for a request, `agentRun` to look at one without making it). The settings panel is a
`UserExtensionContainer.Panel`, the agent's button an `InferenceScopeActions.Action` for the scope kind
`InferenceSession.AGENT` (the application shows it where it shows a run, `InferenceScopeActionBar`); both are removed on
unload. The dialog is the platform's `PromptViewerDialog`, described by a `PromptDescriptor` (the columns of the list, the tabs
Request, Reasoning and Response), and refreshes itself from the store with `refreshFromAnyThread`; its dates use the locale of the UI (the platform's
`PageLanguage` keeps it the one of the user's language) and the time zone of `ExtendedClientDetails`. See the platform's
documentation, https://enerccio.github.io/llm-vaadin-commons/ (extensions, services).
