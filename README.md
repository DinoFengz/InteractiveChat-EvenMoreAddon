# InteractiveChat-EvenMoreAddon

An all-in-one, **hot-pluggable** addon bundle for **InteractiveChat** that replaces **InteractiveChat-DiscordSRV-Addon** with bug fixes, animated GIF tooltips, automatic Nexo/ItemsAdder resource pack loading, PlayerVaultsX & Crates chat previews, and an open developer API (`dev.dinofeng.interactivechat.evenmore.api`).

> **⚠️ Important:** This plugin **conflicts with `InteractiveChat-DiscordSRV-Addon`** because it provides and replaces it (`provides: [InteractiveChatDiscordSrvAddon]`). **Do not install both JARs at the same time.**

> **Disclaimer:** This project is an independent community addon bundle and is **NOT affiliated with, endorsed by, or officially connected to** LoohpJames (`InteractiveChat` / `InteractiveChat-DiscordSRV-Addon`), DiscordSRV, PlayerVaultsX, ExcellentCrates, CrazyCrates, CrateReloaded, Nexo, or ItemsAdder. All product names and trademarks belong to their respective owners. Includes code derived from [InteractiveChat-DiscordSRV-Addon](https://github.com/LOOHP/InteractiveChat-DiscordSRV-Addon) (licensed under GPL-3.0).

---

## Why Use InteractiveChat-EvenMoreAddon?

Instead of juggling separate addons, outdated patches, and manual resource pack reloads, this bundle ships everything in **one modular JAR**:

| Feature | What It Does |
| --- | --- |
| **DiscordSRV AddonPlus** *(optional module)* | Only activated if **DiscordSRV** is installed. Fixes `Title cannot be longer than 256 characters`, strips unparsed MiniMessage tags, and relays InteractiveChat placeholders/embeds to Discord. |
| **Animated GIF Tooltips** | Automatically detects `&k` / `<obfuscated>` text (and custom API `AnimationPredicate`s) in item tooltips and hover text, rendering looping **GIF** attachments (`ToolTip.gif`) with graceful fallback to PNG if static or oversized. |
| **Nexo & ItemsAdder Auto-Packs** | Automatically detects and loads local generated packs (`plugins/Nexo/pack/` and `plugins/ItemsAdder/output/generated.zip`, with URL fallback) and **auto-reloads textures** when Nexo or ItemsAdder finishes generating/reloading packs. |
| **PlayerVaultsX Support** | Lets players share virtual vaults in chat (`[vault1]`, `[vault2]`, `[pv1]`, etc.) with clickable read-only anti-dupe GUI previews in-game and Discord inventory embeds with slot inspection dropdowns. |
| **Mainstream Crates Support** | Supports **ExcellentCrates**, **CrazyCrates**, and **CrateReloaded** out of the box (plus custom plugins via API) to share crate rewards/keys in chat AND automatically send **Discord embed notifications when players open crates and win rewards** (with reward item icon + animated GIF tooltip). |
| **Full Hot-Plug Support** | Cleanly unregisters DiscordSRV subscriptions, JDA listeners, Bukkit listeners, services, scheduled tasks, thread pools, and external classloaders on `onDisable()` — safe to hot-load/reload with PlugMan/PlugManX, AND supports hot-loading external addon module JARs from `modules/`. |
| **Open Developer API** | Clean Java API (`dev.dinofeng.interactivechat.evenmore.api`) to register custom chat placeholders, vault backends, crate backends, animated tooltip detectors, resource pack sources, and hot-loadable modules. |

---

## Installation

1. **Remove** `InteractiveChatDiscordSrvAddon-*.jar` if installed.
2. Make sure **InteractiveChat** is installed (**DiscordSRV is optional** — if missing, the `discordsrv` module is automatically skipped while PlayerVaultsX, Crates, and the Open API stay active).
3. Place `InteractiveChat-EvenMoreAddon-1.0.0.jar` into `plugins/`.
4. *(Optional)* Install any supported integrations (`PlayerVaultsX`, `ExcellentCrates`, `CrazyCrates`, `CrateReloaded`, `Nexo`, `ItemsAdder`, `ImageFrame`, `CraftEngine`).
5. Start the server (or hot-load it). Config files are generated in `plugins/InteractiveChatEvenMoreAddon/`:
   - `config.yml` — DiscordSRV AddonPlus, GIF rendering, Nexo/ItemsAdder pack loading, and embed settings.
   - `evenmore.yml` — Built-in module toggles, regex patterns, snapshot TTL, and external module auto-loading.
   - `modules/` — Drop third-party hot-pluggable addon JARs here.

---

## Chat Placeholders

| Placeholder | Module | In-Game Behavior | Discord Behavior |
| --- | --- | --- | --- |
| `[vault1]`, `[pv1]` | `playervaultx` | Clickable tag opening a read-only vault snapshot GUI | Vault inventory image + item slot dropdown |
| `[crate:<id>]` | `crates` | Clickable tag opening a read-only reward preview GUI | Crate reward inventory embed |
| `[cratekey:<id>]` | `crates` | Shows sender's virtual key count for `<id>` | Formatted text summary |
| `[keys]` | `crates` | Hover lists all virtual keys across detected crate plugins | Formatted text summary |

*(All regex patterns, colors, and permissions are customizable in `evenmore.yml`.)*

- At most 5 different placeholders are resolved per message; repeated ones are loaded only once.
- Permissions can only be checked on the server the sender is on. On other servers of a network, placeholders that need a permission stay plain text.
- Disabling a module also stops it on Discord. To keep vaults in game but off Discord, set `Plus.PlayerVaultX.Enabled: false` in `config.yml`.
- Placeholders work in normal chat out of the box. For commands such as `/msg`, or with `UsePaperModernChatEvent: true`, set `TagEveryIdentifiableMessage: true` in InteractiveChat's `config.yml`, so it knows who sent the message.
- If a player opens the same crate several times within 5 seconds, Discord gets one message that lists the rewards with counts, without images. If a crate plugin gives no win chance, it is shown as `?`.

---

## Commands & Permissions

| Command | Permission | Description |
| --- | --- | --- |
| `/ema status` | `interactivechat.evenmore.admin` | Show active modules, vault/crate providers, placeholders, and snapshots. |
| `/ema reload` | `interactivechat.evenmore.admin` | Reload `evenmore.yml` and active modules. |
| `/ema module list` | `interactivechat.evenmore.admin` | List all built-in and external modules with their state. |
| `/ema module scan` | `interactivechat.evenmore.admin` | Scan `modules/` and hot-load any new external addon JARs. |
| `/ema module enable <id>` | `interactivechat.evenmore.admin` | Enable a module live. |
| `/ema module disable <id>` | `interactivechat.evenmore.admin` | Disable a module live. |
| `/ema module reload <id>` | `interactivechat.evenmore.admin` | Hot-reload a built-in module or replace/reload an external JAR. |
| `/ema module unload <id>` | `interactivechat.evenmore.admin` | Unload an external module and close its classloader. |
| `/ema view <id>` | *(anyone)* | Open a shared read-only preview snapshot. |
| `/icd reloadconfig` / `reloadtexture` / `status` | `interactivechatdiscordsrv.*` | Standard DiscordSRV addon management commands. |

Additional chat permissions:
- `interactivechat.module.vault` (default: `true`)
- `interactivechat.module.crate` (default: `true`)

---

## Open Developer API

Package: `dev.dinofeng.interactivechat.evenmore.api`

Access via `EvenMoreAddonAPI.get()` or Bukkit's `ServicesManager`:

```java
EvenMoreAddonAPI api = EvenMoreAddonAPI.get();

// 1. Register a custom chat placeholder with hover & optional read-only GUI + Discord embed
api.registerPlaceholder(new ChatPlaceholderProvider() {
    @Override public String getId() { return "my-plugin:example"; }
    @Override public Pattern getPattern() { return Pattern.compile("(?i)\\[example\\]"); }
    @Override public Optional<PlaceholderResult> resolve(ChatPlaceholderContext ctx) {
        return Optional.of(PlaceholderResult.builder("§a[Example]")
                .hoverLines(Collections.singletonList("§7Shared by " + ctx.getSenderName()))
                .build());
    }
});

// 2. Flag custom items for animated GIF tooltip rendering in Discord
api.registerAnimationPredicate((item, tooltipComponents) -> hasCustomAnimation(item));

// 3. Register a custom CrateProvider, VaultProvider, or ResourcePackProvider
api.registerCrateProvider(myCrateProvider);
api.registerVaultProvider(myVaultProvider);
api.registerResourcePackProvider(myPackProvider);
```

### Hot-Loadable External Module JARs
Create a JAR implementing `AddonModule` with a `module.yml` in the root:

```yaml
main: com.example.myaddon.MyModule
```

Drop it into `plugins/InteractiveChatEvenMoreAddon/modules/` and run `/ema module scan` — no server restart required.

Unloading a module JAR removes everything it registered in the API. Bukkit listeners and tasks must be removed by the module itself in `onDisable()`.

---

## Project Structure

```text
InteractiveChat-EvenMoreAddon/
├── evenmore-api/     # Open Java API (dev.dinofeng.interactivechat.evenmore.api)
├── evenmore-core/    # Hot-pluggable ModuleManager, ReadOnlySnapshotManager, PlayerVaultsX, Crates, /ema
└── evenmore-bundle/  # Complete bundle integrating DiscordSRV AddonPlus, GIFs, Nexo/IA, and hot-plug fixes
```

## Building

Requires JDK 21 (bytecode targets Java 8 for broad Minecraft server compatibility):

```bash
gradle clean test :evenmore-bundle:packageBundleJar
```

Output JAR: `evenmore-bundle/build/libs/InteractiveChat-EvenMoreAddon-1.0.0.jar`

## Dependencies

- **Required:** [InteractiveChat](https://www.spigotmc.org/resources/75870/)
- **Optional (`softdepend`):** [DiscordSRV](https://www.spigotmc.org/resources/discordsrv.18494/), PlayerVaultsX, ExcellentCrates, CrazyCrates, CrateReloaded, Nexo, ItemsAdder, ImageFrame, CraftEngine
