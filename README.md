# Psst

Minecraft's chat as a chat app. Client-side, Fabric, 1.19.2 to 26.4.

- Channels and DM tabs, members list, player cards with notes and nicknames
- Filters, spam detection, mute
- Search, history across sessions, DM alerts
- Translation (Ollama or DeepL)
- Two looks: an app over the screen, or the game's own chat with tabs
- Server presets, scripts, a plugin API

Anything that sends a command, plays a sound or notifies you is off until you turn it on.

Only 1.20.1 has been played. The other versions build and pass the tests.

## Install

Put the jar for your version in `mods/`, with Fabric API and Fabric Language Kotlin. Mod Menu is optional.
Settings: `/psst`, or the gear in the open chat.

## Server presets

Psst reads common chat formats. For a server it can't read, add `config/psst/servers/<name>.json`, or right-click a
line and choose Sort as › Teach Psst this chat….

A preset also lists the server's channels. No channel command is sent unless it is listed for the server you're on.

See [`examples/servers/`](examples/servers/), [`skyblock/`](skyblock/) (skyblock.net, as a mod) and the fields in
[`ServerPreset.kt`](src/main/kotlin/dev/psst/server/ServerPreset.kt).

## Scripts

`.js` files in `config/psst/scripts/`, sandboxed (no Java, time limit per call). `/psst reload` reads them again.

| | |
|---|---|
| `psst.channel({name, short, pattern, news, prefix})` | A channel of the lines `pattern` finds |
| `psst.hide(regex)` | Hide lines |
| `psst.onLine(fn)` | Each line: `text`, `name`, `rank`, `message`, `dm`, `sent` |
| `psst.onDm(fn)` | Each DM: sender, message |
| `psst.onSent(fn)` | Each message or command you send |
| `psst.log(text)` | Write to the game's log |
| `psst.notify(text)` | A line only you see. Needs `notify` |
| `psst.send(text)` | Send as if typed. Needs `send` |

Allow `notify` and `send` per script in Settings › Plugins. Examples: [`examples/scripts/`](examples/scripts/).

## Plugins

A Fabric mod can add channels, player menu items, server chat formats and listeners through `dev.psst.api`.

```kotlin
class MyPlugin : PsstPlugin {
    override fun onPsst(api: PsstApi) {
        api.playerMenu { name -> listOf(MenuItem("Wave", "~") { /* ... */ }) }
    }
}
```

```json
"entrypoints": { "psst": ["com.example.MyPlugin"] }
```

## Building

JDK 25, with [Pane](https://github.com/lucienmc/pane) cloned beside this repository.

```sh
cd ../pane && ./gradlew publishToMavenLocal
cd ../psst && ./gradlew build      # every version, jars in versions/<v>/build/libs/
./gradlew :1.21.11:build           # one version
```

## License

MIT
