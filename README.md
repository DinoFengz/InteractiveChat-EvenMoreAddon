<div align="center">

# InteractiveChat-EvenMoreAddon (WIP)

**An all-in-one, hot-pluggable addon bundle for InteractiveChat**  
DiscordSRV Integration · Animated GIF Tooltips · MiniMessage Gradient Rendering · Nexo / ItemsAdder Auto-Packs · PlayerVaultsX · Crates Notifications · Open API

<p>
  <a href="https://github.com/DinoFengz/InteractiveChat-EvenMoreAddon/actions"><img alt="Build Status" src="https://img.shields.io/github/actions/workflow/status/DinoFengz/InteractiveChat-EvenMoreAddon/build.yml?branch=main&style=flat-square&label=build"></a>
  <img alt="License GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square">
  <img alt="Java 8+" src="https://img.shields.io/badge/Java-8%2B%20(build%20JDK%2021)-orange?style=flat-square">
  <img alt="Hot-Pluggable" src="https://img.shields.io/badge/hot--plug-PlugManX%20%26%20Modules-brightgreen?style=flat-square">
</p>

[Features](#-features) · [Architecture](#-architecture) · [Installation](#-installation) · [Placeholders](#-chat-placeholders) · [Commands](#-commands--permissions) · [Open API](#-open-developer-api) · [Building](#-building)

</div>

---

> [!WARNING]
> **Conflict Notice:** This plugin provides and replaces `InteractiveChat-DiscordSRV-Addon` (`provides: [InteractiveChatDiscordSrvAddon]`). **Do not install both JARs at the same time.**

> [!IMPORTANT]
> **Disclaimer:** This project is an independent community addon bundle and is **NOT affiliated with, endorsed by, or officially connected to** LoohpJames (`InteractiveChat` / `InteractiveChat-DiscordSRV-Addon`), DiscordSRV, PlayerVaultsX, ExcellentCrates, CrazyCrates, CrateReloaded, Nexo, or ItemsAdder. All product names and trademarks belong to their respective owners. Contains code derived from [InteractiveChat-DiscordSRV-Addon](https://github.com/LOOHP/InteractiveChat-DiscordSRV-Addon) (GPL-3.0).

---

## ✨ Features

| Module / Feature | Description |
| :--- | :--- |
| **💬 DiscordSRV Integration** *(optional)* | Activates automatically only when **DiscordSRV** is installed. Fixes `Title cannot be longer than 256 characters`, safely strips unparsed tags from Discord text/titles, and relays InteractiveChat embeds cleanly. |
| **🎨 MiniMessage & Hex Auto-Parsing** | Auto-detects and parses raw MiniMessage tags (`<b>`, `<gradient:#...:#...>`, `<c:#RRGGBB>`, `<!italic>`, `<obfuscated>`) and hex codes (`&#RRGGBB`, `#RRGGBBtext`) into **real styled gradients, bold, and animated text** inside rendered tooltip images — and cleanly strips formatting from plain Discord text/headers. |
| **🎞️ Zero-Jitter Animated GIF Tooltips** | Renders `&k` / `<obfuscated>` text (and custom API `AnimationPredicate`s) into looping GIFs (`ToolTip.gif`) using a **deterministic shared 256-color palette**, **locked crop bounds across frames** (0 px vertical/horizontal jitter), and a dedicated **low-priority async worker pool**. Falls back gracefully to PNG when static or oversized. |
| **📦 Nexo & ItemsAdder Auto-Packs** | Auto-detects and loads local generated packs (`plugins/Nexo/pack/` and `plugins/ItemsAdder/output/generated.zip`, with URL fallback) and **automatically reloads textures** whenever Nexo or ItemsAdder finishes generating or reloading packs. |
| **🗄️ PlayerVaultsX Integration** | Share virtual vaults in chat (`[vault1]`, `[pv1]`, etc.) with clickable **read-only anti-dupe GUI previews** in-game and Discord inventory embeds with interactive slot inspection dropdowns. |
| **🎁 Crates Integration & Notifications** | Supports **ExcellentCrates**, **CrazyCrates**, and **CrateReloaded** (plus custom backends via API) to preview crate rewards/keys in chat and send **batched Discord embed notifications** when players open crates — automatically showcasing the rarest reward's icon & tooltip (including animated GIFs). |
| **🔌 Full Hot-Plug Support** | Cleanly unregisters DiscordSRV subscriptions, JDA listeners, Bukkit listeners, services, scheduled tasks, `InteractiveChat` Config IDs, thread pools, and external classloaders on `onDisable()` — safe with **PlugMan/PlugManX**, plus hot-loading external addon JARs from `modules/`. |
| **🧩 Open Developer API** | Clean Java API (`dev.dinofeng.interactivechat.evenmore.api`) to register custom chat placeholders, vault/crate providers, animated tooltip detectors, resource pack sources, and hot-loadable modules. |

---

## ⚡ Performance

Hot paths are optimized with single-pass fast paths, cached reflection (`ReflectionUtils`), zero-boxing GIF palette lookup (`RgbIndexCache`), and a dedicated low-priority async GIF worker pool:

| Benchmark (JDK 21, 200,000 ops) | Before | After | Speedup |
| :--- | ---: | ---: | ---: |
| Text sanitizer (plain text) | `166.37 ms` | **`13.41 ms`** | **12.4× faster** |
| Text sanitizer (formatted text) | `471.51 ms` | **`386.44 ms`** | **1.22× faster** |
| MiniMessage detection (plain tooltip lines) | `62.97 ms` | **`11.17 ms`** | **5.6× faster** |
| Reflection lookup (cached miss fallback) | `403.82 ms` | **`36.30 ms`** | **11.1× faster** |
| GIF encode (`400×240`, 10 frames, async) | — | **`81 ms`** (`41 KB`) | **0 ms main thread** |

---

## 🏗 Architecture

```mermaid
flowchart LR
    IC["InteractiveChat (Required)"] --> EMA["InteractiveChat-EvenMoreAddon"]
    EMA --> API["evenmore-api (Open Registry)"]
    EMA --> CORE["evenmore-core (ModuleManager & Snapshots)"]
    CORE --> PV["playervaultx module"]
    CORE --> CR["crates module"]
    CORE --> EXT["modules/*.jar (Hot-Loaded)"]
    EMA -. "optional" .-> DS["discordsrv module (Embeds + GIFs + Auto-Packs)"]
```

---

## 🚀 Installation

1. **Remove** `InteractiveChatDiscordSrvAddon-*.jar` if currently installed.
2. Install **[InteractiveChat](https://www.spigotmc.org/resources/75870/)** *(required)*.
3. Place `InteractiveChat-EvenMoreAddon-*.jar` into `plugins/`.
4. *(Optional)* Install any supported integrations:
   - `DiscordSRV` *(if absent, the `discordsrv` module is cleanly skipped while PlayerVaultsX, Crates, and the Open API stay active)*
   - `PlayerVaultsX`
   - `ExcellentCrates` · `CrazyCrates` · `CrateReloaded`
   - `Nexo` · `ItemsAdder` · `ImageFrame` · `CraftEngine`
5. Start the server (or hot-load with PlugManX). Files generated in `plugins/InteractiveChatEvenMoreAddon/`:
   - `config.yml` — DiscordSRV integration, GIF settings, Nexo/ItemsAdder auto-pack options, and embeds.
   - `evenmore.yml` — Module toggles, placeholder regexes, crate notification format, snapshot TTL, and external module auto-loading.
   - `modules/` — Drop hot-pluggable third-party addon JARs here.

---

## 💬 Chat Placeholders

| Placeholder | Module | In-Game Behavior | Discord Behavior |
| :--- | :--- | :--- | :--- |
| `[vault1]`, `[pv1]` | `playervaultx` | Clickable tag opening a read-only vault snapshot GUI | Vault inventory image + item slot dropdown |
| `[crate:<id>]` | `crates` | Clickable tag opening a read-only reward preview GUI | Crate reward inventory embed |
| `[cratekey:<id>]` | `crates` | Shows sender's virtual key count for `<id>` | Formatted text summary |
| `[keys]` | `crates` | Hover lists all virtual keys across detected crate plugins | Formatted text summary |

> [!NOTE]
> - Up to **5 distinct placeholders** are resolved per message; repeated ones are loaded only once.
> - Permissions are checked on the server where the sender is online. On other backend servers in a network, placeholders requiring permissions remain plain text.
> - Disabling a module also disables it on Discord. To keep vaults in-game only, set `Plus.PlayerVaultX.Enabled: false` in `config.yml`.
> - For commands such as `/msg` or when using `UsePaperModernChatEvent: true`, set `TagEveryIdentifiableMessage: true` in InteractiveChat's `config.yml`.
> - Opening the same crate multiple times within 5 seconds batches rewards into **one Discord embed** with counts and showcases the **rarest reward's icon & tooltip**. Unknown win chances display as `?`.

---

## 🛠 Commands & Permissions

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/ema status` | `interactivechat.evenmore.admin` | Show active modules, vault/crate providers, placeholders, and snapshots. |
| `/ema reload` | `interactivechat.evenmore.admin` | Reload `evenmore.yml` and active modules. |
| `/ema module list` | `interactivechat.evenmore.admin` | List all built-in and external modules with their state. |
| `/ema module scan` | `interactivechat.evenmore.admin` | Scan `modules/` and hot-load new external addon JARs. |
| `/ema module enable <id>` | `interactivechat.evenmore.admin` | Enable a module live. |
| `/ema module disable <id>` | `interactivechat.evenmore.admin` | Disable a module live. |
| `/ema module reload <id>` | `interactivechat.evenmore.admin` | Hot-reload a built-in module or replace/reload an external JAR. |
| `/ema module unload <id>` | `interactivechat.evenmore.admin` | Unload an external module and close its classloader. |
| `/ema view <id>` | *(everyone)* | Open a shared read-only preview snapshot. |
| `/icd reloadconfig` · `reloadtexture` · `status` | `interactivechatdiscordsrv.*` | Standard DiscordSRV addon management commands. |

**Chat Permissions:**
- `interactivechat.module.vault` *(default: `true`)* — Share vaults in chat.
- `interactivechat.module.crate` *(default: `true`)* — Share crates and keys in chat.

---

## 🧩 Open Developer API

Package: `dev.dinofeng.interactivechat.evenmore.api`  
Access via `EvenMoreAddonAPI.get()` or Bukkit's `ServicesManager`.

<details>
<summary><b>Click to view API usage examples</b></summary>

```java
EvenMoreAddonAPI api = EvenMoreAddonAPI.get();

// 1. Custom chat placeholder with hover, optional read-only GUI & Discord embed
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

// 3. Register custom Crate / Vault / ResourcePack providers or crate-open listeners
api.registerCrateProvider(myCrateProvider);
api.registerVaultProvider(myVaultProvider);
api.registerResourcePackProvider(myPackProvider);
api.registerCrateOpenListener(record -> log(record.getPlayerName() + " won " + record.getRewardName()));
```

### Hot-Loadable External Module JARs

Implement `AddonModule`, place a `module.yml` at the JAR root:

```yaml
main: com.example.myaddon.MyModule
```

Drop the JAR into `plugins/InteractiveChatEvenMoreAddon/modules/` and run `/ema module scan` — **no restart required**. Unloading removes everything registered via the API; modules should unregister their own Bukkit listeners/tasks inside `onDisable()`.

</details>

---

## 📂 Project Structure

```text
InteractiveChat-EvenMoreAddon/
├── .github/workflows/build.yml
├── evenmore-api/     # Open Java API (dev.dinofeng.interactivechat.evenmore.api)
│   └── .../{animation, crate, module, placeholder, resourcepack, vault}/
├── evenmore-core/    # Core runtime & built-in modules (dev.dinofeng.interactivechat.evenmore.core)
│   └── .../{bridge, command, crate, module, snapshot, util, vault}/
└── evenmore-bundle/  # Packaged bundle JAR (DiscordSRV module, MiniMessage, GIFs, Nexo/IA, hot-plug)
    └── src/main/{java, resources}/
```

---

## 🔨 Building

Requires **JDK 21** (compiled bytecode targets **Java 8** for wide server compatibility):

```bash
gradle clean test :evenmore-bundle:packageBundleJar
```

Output JAR: `evenmore-bundle/build/libs/InteractiveChat-EvenMoreAddon-*.jar`

---

## 📄 Dependencies & License

- **Required:** [InteractiveChat](https://www.spigotmc.org/resources/75870/)
- **Optional (`softdepend`):** [DiscordSRV](https://www.spigotmc.org/resources/discordsrv.18494/), PlayerVaultsX, ExcellentCrates, CrazyCrates, CrateReloaded, Nexo, ItemsAdder, ImageFrame, CraftEngine
- **License:** [GPL-3.0](LICENSE) — includes code based on [InteractiveChat-DiscordSRV-Addon](https://github.com/LOOHP/InteractiveChat-DiscordSRV-Addon) by **LoohpJames**.
