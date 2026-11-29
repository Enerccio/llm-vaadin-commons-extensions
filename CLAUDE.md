# CLAUDE.md

LLM Vaadin Commons Extensions: OSGi bundles for any application on llm-vaadin-commons (the platform,
`io.github.enerccio:llm-vaadin-commons`, packages `com.github.enerccio.llm.commons.*`, documentation
https://enerccio.github.io/llm-vaadin-commons/). Java 25, Maven, one module per extension under the parent `pom.xml`
(group `io.github.enerccio.llmc.extensions`, packages `com.github.enerccio.llmc.extensions.<name>`).

## Rules

- **Platform only.** An extension here depends on `llm-vaadin-commons` (provided) and nothing of an application: no
  application classes, no application names (Marginalia, Joi) in code, texts or READMEs, no story concepts. An extension
  that needs an application's classes belongs in that application's repository.
- **Stored names stay.** The symbolic name (`Bundle-SymbolicName` = the artifact id), the extension id of an AI provider
  (`EXTENSION_ID`, stored with every AI), setting keys and tokenizer names are what installations keep; changing one loses
  their data or leaves an old JAR loaded next to the new one. Never change them without a migration story (CHANGELOG, major
  version).
- **Versions:** all extensions share the version of the parent POM (2.0.0 was the first, above Marginalia's 1.9.x so the
  new JARs win over the old ones). `llm-vaadin-commons.version` is the platform they are built against.
- **Logging:** never `LoggerFactory`; in `onExtensionLoad` use `parentService.createLogger(bundle)` (`OsgiService`).
- **Texts:** each extension's UI texts are `public static final String` constants of its `PluginLocalizationBundle`
  subclass with `ja`, `zh`, `fr`, `es`, `de`, `ko` and `it` translations in `loadKeys()`; never a literal at the call site.
- **Dialogs that take input** use `DialogFocus.onOpen` and `DialogShortcuts.submitWith` (`ui.widgets` of the platform).
- **Styles:** the platform's `CssStyles`; a style of one extension stays in its own CSS (`ExtensionHasCss`).
- **`@Extendable` hooks:** a decorator names methods, arguments and locals of the platform's `@PublicAPI`; check them
  against the platform version the extensions are built for.
- **Places in the UI** come from the platform, never from an application's class: a panel of the user's settings is a
  `UserExtensionContainer.Panel`, a button next to a run of a kind of inference (`InferenceSession.AGENT`, ...) an
  `InferenceScopeActions.Action`, a dialog of requests/prompts the `PromptViewerDialog` with a `PromptDescriptor`. Register in
  `onExtensionLoad`, unregister in `onExtensionUnload`.
- **Chinese:** the platform's `L` texts in Chinese are `chinese-localization/LocalizationBundleZH`; a key added to `L` in
  the platform gets its Chinese text there (`LocalizationBundleZHTest` checks every key).
- Every extension has a `README.md` (what it does, what it sends where, settings, for developers). Record every change
  users or applications can notice in `CHANGELOG.md` under `[Unreleased]`.

## Commands

```sh
mvn -f ../llm-vaadin-commons install -DskipTests   # the platform into ~/.m2 first (or from an application's submodule)
mvn clean package                                  # every extension and its tests; JARs in */target/*.jar
mvn clean package -pl grok
```

The tests are plain unit tests with fake servers (`FakeGrokServer`, `FakeAnthropicServer`): no network, no API key.
