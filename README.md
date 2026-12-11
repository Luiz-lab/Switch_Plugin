# Profiles Switcher (Plugin Profiles)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

An IntelliJ Platform plugin (id `dev.calixto.pluginprofiles`) that groups your installed plugins into **named profiles**
and lets you switch between them, so the IDE only runs what you need for the task at hand.
Profile names are entirely user-defined (nothing is pre-registered) and there is a limit of **5 profiles**.

## Features

- **Settings | Tools | Plugin Profiles**: create, rename and delete profiles; tick the plugins of each profile
  (searchable list with name, id and bundled/essential tags; essential plugins and this plugin are disabled for selection).
  Names must be non-empty, unique (case-insensitive) and at most 40 characters.
- **Tools | Switch Plugin Profile...**: pick a profile, review a preview (to enable / to disable / kept because of
  dependencies / blocked) and, on confirmation, apply it and optionally restart the IDE.
- **Managed scope** = union of all profiles' plugins. Plugins outside every profile are never touched.
- Enable = profile plugins + transitive required dependencies. Disable = managed minus enabled. Never touched: essential
  plugins, this plugin and plugins flagged as implementation detail. A bundled plugin is kept if an active plugin depends
  on it. A required dependency that is not installed **blocks** the switch.
- State is stored in `pluginProfiles.xml`. If a switch is interrupted, the next start offers to revert it.
- English and Brazilian Portuguese UI (resource bundle `messages/ProfilesBundle*.properties`).

Enabling/disabling plugins is **global to the IDE** (`disabled_plugins.txt`), not per project. A restart is required.

## Install

From JetBrains Marketplace (once published), or from disk: **Settings | Plugins | gear | Install Plugin from Disk...**,
choose `build/distributions/plugin-profiles-<version>.zip` and restart the IDE.

## Build

Requirements: JDK 25. Target platform IntelliJ IDEA 2026.2 (sinceBuild 262, no untilBuild).

```
./gradlew test            # unit tests (pure domain + service)
./gradlew buildPlugin     # builds build/distributions/plugin-profiles-<version>.zip
./gradlew verifyPlugin    # Plugin Verifier: local IDE + recommended IDEs
./gradlew runIde          # sandbox IDE for manual testing
```

The platform is taken from a local IDE when `/Applications/IntelliJ IDEA.app` exists; override with
`-PplatformLocalPath=/path/to/IDE`. If the path does not exist (e.g. CI), IntelliJ IDEA `platformVersion`
(default `2026.2`, `-PplatformVersion=...`) is downloaded instead.

## Signing and publishing

Secrets are read from environment variables only; nothing is stored in the repository, and the build works when they are unset.

| Variable | Purpose |
| --- | --- |
| `CERTIFICATE_CHAIN` | Contents of the certificate chain (PEM) for `signPlugin` |
| `PRIVATE_KEY` | Contents of the private key (PEM) for `signPlugin` |
| `PRIVATE_KEY_PASSWORD` | Password of the private key |
| `PUBLISH_TOKEN` | JetBrains Marketplace permanent token for `publishPlugin` |

```
./gradlew signPlugin       # build/distributions/plugin-profiles-<version>-signed.zip
./gradlew publishPlugin    # signs (if configured) and uploads to the Marketplace
```

See the [JetBrains signing guide](https://plugins.jetbrains.com/docs/intellij/plugin-signing.html) to generate the key pair.
The first upload of a new plugin must be done manually through the Marketplace web UI.

## Internal API usage

There is no public API to list all installed plugins (including disabled ones) with their dependencies, nor to
enable/disable plugins persistently. All internal API usage (`PluginManagerCore`, `PluginEnabler`, `ApplicationInfoEx`,
`IdeaPluginDescriptorImpl`) is **isolated in one file**,
`src/main/kotlin/dev/calixto/pluginprofiles/platform/IdePluginStateGateway.kt`, behind the `PluginStateGateway` interface.

`verifyPlugin` reports these as *Internal API usages* (warning). They are not compatibility errors, so the build does not
fail on them (see `failureLevel` in `build.gradle.kts`), but Marketplace reviewers may question them; if the platform
ever offers a public API, only the gateway implementation needs replacing. A draft request for such an API is in
[docs/youtrack-internal-api-request.md](docs/youtrack-internal-api-request.md).

## Known limitations

- Dependencies declared only through content modules do not appear in `IdeaPluginDescriptor.getDependencies()`.
- A switch always asks for a restart.
- No per-project binding, status bar widget or import/export (out of MVP scope).

## License

[MIT](LICENSE) - Copyright (c) 2026 Luiz Calixto.

---

## Resumo em portugues

Plugin que agrupa plugins instalados em ate 5 **profiles** nomeados e alterna entre eles
(**Settings | Tools | Plugin Profiles** e **Tools | Switch Plugin Profile...**). Mostra uma previa antes de aplicar,
respeita dependencias, nunca toca em plugins essenciais nem em si mesmo, e exige reiniciar a IDE.
A interface esta disponivel em ingles e portugues (Brasil). Build: `./gradlew test buildPlugin verifyPlugin`.
Licenca MIT.
