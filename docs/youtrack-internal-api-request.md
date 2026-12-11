# Draft YouTrack issue (DO NOT SUBMIT AUTOMATICALLY)

Project: **IJPL** - Subsystem: **Internal API** (or Plugin Management)
Type: Feature / API request

## Summary

Public API to enumerate installed plugins (including disabled ones, with their dependencies) and to enable/disable plugins persistently

## Description

I develop "Profiles Switcher" (`dev.calixto.pluginprofiles`), a plugin that lets users group installed plugins into
named profiles (for example "Java", "Mobile") and switch between them to keep the IDE lean. Switching enables the
profile's plugins plus their required dependencies, disables the other managed plugins, and offers an IDE restart.

The platform has no public API for the two things this needs, so the plugin currently uses `@ApiStatus.Internal` classes.
This blocks a clean JetBrains Marketplace approval, and it makes the plugin fragile across releases.

### Internal APIs currently used

All usages are isolated in `platform/IdePluginStateGateway.kt`:

| API | Used for |
| --- | --- |
| `PluginManagerCore.getPlugins()` | Inventory of installed plugin descriptors (name, id, bundled, dependencies, implementation-detail flag) |
| `PluginManagerCore.CORE_ID`, `PluginManagerCore.looksLikePlatformPluginAlias()` | Treat the core as essential; resolve `com.intellij.modules.*` aliases supplied by the platform |
| `IdeaPluginDescriptorImpl.getPluginAliases()` | Resolve module aliases (for example `com.intellij.modules.java`) to the owning plugin when computing dependency closure |
| `PluginEnabler.getInstance()` / `isDisabled` / `enable` / `disable` | Read and change the persistent enabled state (`disabled_plugins.txt`) |
| `ApplicationInfoEx.getEssentialPluginIds()` | Never offer or touch plugins that the product declares essential |
| `ApplicationEx.isRestartCapable()` / `Application.restart()` | Offer an IDE restart after the change |

### Requested API

1. A public, read-only service that returns all installed plugins, including disabled ones, with: id, name, bundled flag,
   enabled state, whether it is essential/non-disableable, required and optional dependencies (with module aliases already
   resolved), and whether it is an implementation detail.
2. A public service to enable and disable a set of plugins persistently (with a result per plugin), honouring dependency
   rules, plus a way to know whether the change can be applied dynamically or requires a restart.
3. A public way to ask whether a plugin can be disabled (essential plugins).

### Use case

Users with many plugins (several languages/frameworks) want a cleaner, faster IDE for a given kind of work without
manually toggling dozens of plugins in Settings | Plugins. A profile switcher needs to compute the dependency closure of
the plugins to enable, and to disable the others without breaking plugins that remain active.

### Why `PluginManagerConfigurableService.showPluginConfigurableAndEnable` is not sufficient

That method opens the Plugins settings UI and enables plugins interactively: it does not let a plugin enumerate installed
plugins and dependencies, it cannot disable plugins, it works on user confirmation in a dialog (no programmatic result per
plugin), and it cannot be used to apply a computed diff of many enable/disable operations. It addresses "install/enable this
plugin" flows, not bulk, programmatic state changes.

### Impact

Without a public API, plugins with this legitimate use case must depend on internal classes that may change without notice and
may be rejected or flagged by Marketplace review. A small, stable API would remove that risk for this and similar tools
(environment/workspace managers, onboarding tools, educational products).

Environment: IntelliJ IDEA 2026.2 (build 262), IntelliJ Platform Gradle Plugin 2.20.1.
