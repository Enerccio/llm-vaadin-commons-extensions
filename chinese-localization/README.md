# Chinese localization

Adds Simplified Chinese (中文（简体）) to the languages of the user interface: the texts of the platform (login,
users, models, settings, administration, the shared words) and the formats of dates and numbers.

## Usage

Install the JAR (see [Installing](../README.md#installing)). *中文（简体）* then appears in the language selector of
the application; each user picks their own language, and the page reloads with it. Unloading the extension removes the
language; users who had it see the default language (English) until they pick another one.

An application's own texts are not here: an application that has them in Chinese ships them as an extension of its own,
which registers its `TextBundle`s for the language. With this extension alone the application's own texts are shown in
English; with the application's extension alone Chinese is not offered.

The JAR has to be built against the version of the platform the application runs (see
[Building](../README.md#building)): it names every key of the platform's `L` of that version, so one built against a
newer platform does not load on an older one.

## For developers

`ChineseLocalizationExtension` implements `ExtensionHasLocalization` and returns `LocalizationBundleZH`, the Chinese text
of every key of the platform's `L` (`LocalizationBundleZHTest` checks every key and the `%s`/`%d` placeholders of the
English text). The platform registers it when the extension is loaded and removes it when it is unloaded. A key the
platform adds later is shown in English until it is translated here. Copy the extension to add another language.
