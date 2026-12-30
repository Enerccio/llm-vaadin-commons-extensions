# Changelog

All notable changes to these extensions are documented in this file. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the extensions follow
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- `chinese-localization`: the Chinese texts of the new features of llm-vaadin-commons: the custom reasoning effort, allowing
  an MCP client, the login of clients (device login, pairing a device, API access), the card arbiter of a GPU, the pause
  of a run, the webhooks, the permission Web search and replacing a model.
- `anthropic`, `google-genai`, `grok`: the custom reasoning effort (`ReasoningEffort.CUSTOM`, a text for OpenAI-compatible
  models) leaves the effort to the model: Gemini thinks at its default (thoughts shown), Grok gets no effort, a Claude
  model with a thinking budget gets the middle budget (8192 tokens), an adaptive one no effort.
- `anthropic`, `google-genai`: the reasoning token budget of the AI (`TokenLimits.reasoningTokens`) replaces the one of the effort, for
  Claude models with a thinking budget and all Gemini models.
- `anthropic`: prompt caching. A new setting of the AI, **Prompt caching** (5 minutes, the default also for the AIs that
  exist; 1 hour; off; setting key `promptCache`), asks Anthropic to cache the prompt (`cache_control` of the request,
  automatic caching), so the next request that starts the same way reads that part from the cache.

### Changed

- German texts address the user with "du" everywhere.
- Built against llm-vaadin-commons 1.1.0.
- `name-provider`: the import of the names dataset is no part of a normal build, which packs the committed
  `name-lists.json` without network; `mvn package -pl name-provider -Pimport-names` runs it.
- `prompt-history`: the dates of the dialog are in the format of the user's language and the time zone of the browser.
- `prompt-history`: the histories of agent runs are those of the 10 runs that sent a request last; the button of a run
  without a history shows an empty list.
- `anthropic`, `google-genai`, `grok`: the retries are limited to 0 to 10, in stored settings and in the form.

### Fixed

- `anthropic`: a request with a JSON schema the structured outputs of the API don't take (a `minItems` above 1,
  `maxItems`, `minLength`/`maxLength`, `minimum`/`maximum`, `oneOf`, an object without `additionalProperties: false`)
  was rejected with a 400. The schema sent is now a copy without them (`AnthropicMessages.forAnthropic`: `minItems`
  becomes 1, `oneOf` becomes `anyOf`); the answer is still checked against the schema of the caller.
- `anthropic`: an agent run that went on after a pause (or whose tools, system prompt or earlier messages changed) was
  refused with "Invalid `signature` in `thinking` block. The block is bound to a different conversation". A request
  that sends thinking blocks back now asks the API to drop the blocks bound to another conversation
  (`block_binding.prefix_mismatch_behavior: drop_block`, beta `thinking-binding-controls-2026-08-01`), and a request
  that does not think leaves the kept blocks out.
- `anthropic`, `google-genai`: a round that has to answer in text (`round(..., noFunctionCalls)`) was sent without the
  definitions of the functions, so the cached prompt of the run was lost. The request now keeps them and forbids the
  calls (tool choice `none`, function calling mode `NONE`).
- `google-genai`: a conversation whose calls carry what another provider kept as their signature failed before it was
  sent; such a call now counts as one without a thought signature.
- `google-genai`: a stream that ended without a finish reason counted as a complete answer; it is the connection error.
- `anthropic`, `google-genai`, `grok`: an answer that was stopped after reasoning only (no text, no call) was an empty
  answer; it is the error "The model gave no answer" with the reason.
- `anthropic`: a call the model did not name went back to the model under another id than its result.
- `google-genai`: a request stopped just before its HTTP call started was still sent.
- `grok`: the result of a call that has no content was left out; it is sent with an empty text.
- `prompt-history`: an unloaded or updated extension left its histories in the sessions of the logged-in users.
  Unloading now takes them out and closes the open dialogs.
- `prompt-history`: opening the history of runs that had sent no request dropped the histories of other runs.
- `name-generator`: a provider of categories kept a chain for every title it ever returned, and two users with the same
  title and other words retrained it at every call. A provider now keeps the 64 chains used last, by title and words.
- `place-provider`: a place name of punctuation only (`?`) was answered with the most important place of the data; it
  is now not found.

## [2.0.0] - 2026-11-29

### Added

- The extensions that need no application, moved out of Marginalia (where they were 1.9.1): `anthropic`, `google-genai`,
  `grok`, `gemma4toolsfix`, `name-generator`, `name-provider`, `place-provider` and `prompt-history`, built against
  llm-vaadin-commons 1.0.0 only. The history before this version is Marginalia's.
- `chinese-localization`: Simplified Chinese for the platform's texts (`L`) and the formats, split out of Marginalia's
  `chineselocalization`, which keeps Marginalia's texts and prompts and needs this one for the language to be offered.

### Changed

- Packages `com.github.enerccio.llmc.extensions.*` (were `com.github.enerccio.marginalia.extensions.*`), group
  `io.github.enerccio.llmc.extensions`. The symbolic names and the extension ids of the providers are the same, so the
  AIs and settings of an installation are kept and the new JARs replace the old ones.
- `prompt-history` adds its settings panel through the platform's `UserExtensionContainer` and the button of an
  agent's run through `InferenceScopeActions` (no decorators of application classes any more), and shows the requests in
  the platform's `PromptViewerDialog`.
- The internal header Google Gen AI's client uses to find a running request is `X-Llmc-Request` (it is never sent).

[Unreleased]: https://github.com/Enerccio/llm-vaadin-commons-extensions/compare/v2.0.0...HEAD
[2.0.0]: https://github.com/Enerccio/llm-vaadin-commons-extensions/releases/tag/v2.0.0
