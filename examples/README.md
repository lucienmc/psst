# Examples

## `packs/`: a server pack

[`packs/example/pack.js`](packs/example/pack.js) is a pack for a made-up server with chat lines like `[VIP] Bob: hi`
and DMs like `[Bob -> me] hi` (EssentialsX's defaults). To use one, copy its folder (or a zip of it) to
`config/psst/packs/`, change it to your server's lines, run `/psst reload`, then accept it: `/psst packs`.

A pack is JavaScript: `pack.js`, and more `.js` files in `scripts/` if you like. It declares what the server is like;
Psst reads that without running anything else of it, so it can show you what a pack sends before you accept it, and
gives each filter and request a toggle. Regexes are strings or `/literals/`; for named groups use
``String.raw`(?<name>\w+)` ``, as the sandbox's literals don't have them.

| Call | Declares |
|---|---|
| `psst.pack({id, name, version, addresses, permissions})` | Who it is. Required. `id` is the folder's name if not said; yours takes the place of a mod's of the same id. `addresses`: used while the server's address contains any of them; `["*"]` is every server and singleplayer |
| `psst.chat({sent, dm, line})` | Regexes on a line without formatting: a DM you sent, one you got, a player's chat. Each needs the groups `name` and `message`, and `rank` if the line has one. A line none finds is the server's own |
| `psst.commands({dm, reply, ignore, ...})` | What Psst sends for you, without `/`; `{name}` is the player's |
| `psst.channel({name, pattern, switch, prefix, news, apart, whenSeen, servers})` | A channel. `switch` is sent once on opening it, `prefix` before each message; neither, and it only shows lines. `news` is those of its lines in Global too, `apart` keeps the rest out of the compact and the game's chat, `whenSeen` hides it until a line comes. One named `Global` says what Global sends |
| `psst.filter({name, pattern, enabled})` | A kind of line you can hide |
| `psst.replace("regex => replacement")` | A correction to what you send |
| `psst.actionBar(regex)` | Lines shown over the hotbar instead |
| `psst.playerMenu({label, command})`, `psst.serverMenu({label, command})` | A menu item that sends a command |
| `psst.request({title, asks, follow, timeout, seconds, done, buttons})` | What the server asks in chat and waits on, shown as a banner with buttons |
| `psst.serverLines({fromStrangers})`, `psst.servers({url, names, players, updated})` | Server lines that look like a player's; which of a network's servers you are on |

A pack for every server (`["*"]`) can't declare one server's chat: only its filters, replacements, action bar lines,
menus, requests and code are used.

Anything else a script can do (`psst.group`, `psst.onLine`, `psst.command`, timers...) works in a pack too, on its addresses; what
sends or writes to you needs `permissions: ["send", "notify"]` in `psst.pack`, granted when you accept it.

Every field, with what it is for, is in
[`ServerPreset.kt`](../src/main/kotlin/dev/psst/server/ServerPreset.kt). A real pack, tested against real lines, is
[`packs/skyblock.net/`](../packs/skyblock.net/pack.js).

Rather than writing regexes by hand, you can right-click a player's line in the chat and choose Sort as › Teach
Psst this chat…. It writes a pack from that line.

## In VS Code

Open the folder `config/psst/` of your game (or of the Modrinth profile): Psst writes `psst.d.ts` and `jsconfig.json`
there, so packs and scripts get completion, documentation on hover and type errors. In this repository it works as is.

## `scripts/`: scripts

Copy one to `config/psst/scripts/`, then run `/psst reload`.

- [`arena.js`](scripts/arena.js): a channel for a minigame's lines, a filter for its announcements, and listeners.
  It needs no permission.
- [`away.js`](scripts/away.js): after 10 minutes without you sending anything, a DM gets an answer saying you are away. It
  needs `send` and `notify`, which you allow in Settings › Plugins.
