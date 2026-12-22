# LLM Vaadin Commons Extensions

Extensions (OSGi bundles) for any application built on [llm-vaadin-commons](https://github.com/Enerccio/llm-vaadin-commons)
([documentation](https://enerccio.github.io/llm-vaadin-commons/)). They use the platform only, never an application's
classes, so one JAR works in every application on the same version of the platform.

| Extension | What it does |
|---|---|
| [anthropic](anthropic/README.md) | Anthropic Claude as an inference provider (the Anthropic Java SDK, embedded). |
| [google-genai](google-genai/README.md) | Google Gemini as an inference provider (the Google Gen AI SDK, embedded). |
| [grok](grok/README.md) | xAI Grok as an inference provider (the xAI REST API, nothing embedded). |
| [gemma4toolsfix](gemma4toolsfix/README.md) | Sends tool results to Gemma 4 models with the role their chat template understands. |
| [name-generator](name-generator/README.md) | Invents names (Markov chains trained on name lists) for the model, agents and the command bar. |
| [name-provider](name-provider/README.md) | Real first names and surnames of many countries for the model, agents and the command bar. |
| [place-provider](place-provider/README.md) | Real places of the Earth to look up for the model, agents and the command bar. |
| [prompt-history](prompt-history/README.md) | The last requests sent to the models in a session, with the answers and the reasoning. |
| [chinese-localization](chinese-localization/README.md) | Simplified Chinese for the texts of the platform. |

## Installing

Build the JARs (below) and install them in the application: Administration → Extensions → upload, the HTTP API
(`PUT /api/v1/admin/extensions/<jar>`), or copy them into the `extensions` folder of the application's data folder and
restart it. An extension replaces an installed one with the same symbolic name.

The symbolic names are the folder names and the AIs of a provider keep their extension id, so an installation that has
`anthropic`, `google-genai`, `grok`, `gemma4toolsfix`, `name-generator`, `name-provider`, `place-provider` or
`prompt-history` in a version before 2.0.0 (1.9.x, when they were built with an application and had other packages)
keeps its AIs and settings: the 2.0.0 JARs are newer and replace the old ones. `chinese-localization` has the texts of
the platform only: an application that has its own texts and prompts in Chinese ships them in an extension of its own
(with another symbolic name), which needs `chinese-localization` installed for the language to be offered.

Install the JARs built against the version of the platform the application runs (the application says which
llm-vaadin-commons it is built on; see [Building](#building)). An extension built against a newer platform can name
classes, methods or texts an older one lacks and then fails to load or at its first use: `chinese-localization`, for
one, has a text for every key of the platform's `L` it is built against, and a key the running platform lacks is an
error. After an update of the application, install the extensions built against its new platform.

## Building

JDK 25 and Maven 3.9, with llm-vaadin-commons installed in the local repository first:

```sh
git clone https://github.com/Enerccio/llm-vaadin-commons && mvn -f llm-vaadin-commons install -DskipTests
mvn package                      # every extension, JARs in */target/*.jar
mvn package -pl grok             # one
```

`llm-vaadin-commons.version` in `pom.xml` is the platform the extensions are built against; build them against the
version the application runs: check out the platform at that version before its `install`, and
`mvn package -Dllm-vaadin-commons.version=<version>`.

## License

See [LICENSE](LICENSE).
