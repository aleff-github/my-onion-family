# Translation

English is the default in app/src/main/res/values/strings.xml. Italian is in values-it/strings.xml. Add new locales in values-<language>/strings.xml, keeping identical resource names and numbered format placeholders. Translate UI, errors and accessibility labels, but not protocol identifiers or nicknames. Do not hardcode visible text in Kotlin. Run gradle :app:lintDebug locally.

Use the bundled `./gradlew :app:lintDebug`. Its `verifyUiResources` prerequisite also rejects nonempty string literals in the UI package and requires matching keys and numbered placeholders across translations. Keep technical constants outside the UI package. Number/date formatting follows the current Android configuration locale.
