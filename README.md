# Psst

Minecraft's chat as a chat app. Client-side, Fabric, 1.19.2 to 26.4.

- Channels and DM tabs, members list, player cards with notes and nicknames
- Filters, spam detection, mute
- Your name highlighted when someone says it, on any server
- Search, history across sessions, DM alerts
- Translation (DeepL, with your own key)
- Two looks: an app over the screen, or the game's own chat with tabs
- Server packs, scripts, a plugin API

Anything that sends a command, plays a sound or notifies you is off until you turn it on.

Only 1.20.1 has been played. The other versions build and pass the tests.

## Install

Put the jar for your version in `mods/`, with Fabric API and Fabric Language Kotlin. Mod Menu is optional.
Settings: `/psst`, or the gear in the open chat.

## Server packs

Psst reads common chat formats. For everything else about a server there is its pack: a folder, or a zip of it, in
`config/psst/packs/`.

```
skyblock.net/
  pack.js       who it is, and its server's chat: formats, channels, filters, menus, requests
  scripts/      more .js files, if you like
```

```js
psst.pack({ name: "Example", addresses: ["example.net"] });
psst.channel({ name: "Trade", pattern: /^\[Trade\] /, prefix: "/trade" });
psst.filter({ name: "Votes", pattern: /^\[Vote\] / });
```

A pack whose address is `"*"` is for every server: filters, menus, prompts and scripts of your own. A new or
changed pack is off until you have read what it sends and accepted it: `/psst packs`. Everything it adds
applies on its addresses only. To make one for a server Psst can't read, right-click a line and choose Sort as ›
Teach Psst this chat….

[`packs/skyblock.net/`](packs/skyblock.net/) is a real one (each release has it as a zip),
[`examples/`](examples/) explains every part.

## Scripts

`.js` files in `config/psst/scripts/` (everywhere) or a pack's `scripts/` (on its server), sandboxed: no Java, a time
limit per call. `/psst reload` reads them again.

| | |
|---|---|
| `psst.channel({name, short, pattern, news, prefix})` | A channel of the lines `pattern` finds |
| `psst.hide(regex)` | Hide lines |
| `psst.group(fn)` | The members panel's and the Tab list's groups: `fn(player)` returns `{name, order, color}`, or nothing |
| `psst.onLine(fn)` | Each line: `text`, `name`, `rank`, `message`, `dm`, `sent` |
| `psst.onDm(fn)` | Each DM: sender, message |
| `psst.onSent(fn)` | Each chat message you send |
| `psst.playerMenu(label, fn)`, `psst.serverMenu(label, fn)` | A menu item; a player's gets their name |
| `psst.command(name, fn)` | `/name args`, run here and not sent |
| `psst.prompt({title, text, face, seconds, buttons})` | A banner with buttons (`{label, primary, run}`); returns a function that takes it away |
| `psst.after(ms, fn)`, `psst.every(ms, fn)` | Timers, 250 ms at least; return a function that cancels |
| `psst.save(key, value)`, `psst.load(key)` | Strings kept between sessions, 64 KB a script |
| `psst.setting(key, label, start)` | A toggle in Settings › Plugins; returns a function giving its value |
| `psst.server()` | `{address, subServer}`, or nothing off a server |
| `psst.log(text)` | Write to the game's log |
| `psst.notify(text)` | A line only you see. Needs `notify` |
| `psst.send(text)` | Send as if typed. Needs `send` |

Allow `notify` and `send` per script in Settings › Plugins. Examples: [`examples/scripts/`](examples/scripts/).

## Plugins

A Fabric mod can add channels, menu items, commands, prompts, server chat formats and listeners through
`dev.psst.api`, everywhere or for some servers (`api.forServers("skyblock.net")`), each removable. It can ship a pack
too, as `psst/packs/<id>/` in its jar.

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
