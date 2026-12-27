# Examples

## `packs/`: a server pack

[`packs/example/`](packs/example/) is a pack for a made-up server with chat lines like `[VIP] Bob: hi` and DMs like
`[Bob -> me] hi` (EssentialsX's defaults). To use one, copy its folder (or a zip of it) to `config/psst/packs/`, change
it to your server's lines, run `/psst reload`, then accept it: `/psst packs`.

`pack.json`:

- `id`: what tells it from others; yours takes the place of a mod's of the same id.
- `name`, `version`, and `format`, which is 1.
- `addresses`: the pack is used while the server's address contains any of these. `["*"]` is every server and
  singleplayer: of its `server.json`, only `filters`, `replacements`, `actionBar`, `menus` and `prompts` are then
  used, with its scripts.
- `permissions`: what its scripts may do, `send` and `notify`, granted when you accept the pack.

`server.json`:

- `chat`: regexes tried on each line, without its formatting. `sent` is a DM you sent, `dm` one you got,
  `line` a player's chat. Each one needs the named groups `name` and `message`, and `rank` if the line has one. A
  line that none of them finds is the server's own, and goes to # Server.
- `commands`: what Psst sends for you. `{name}` is the player's name, and there is no `/` at the start. `reply` is
  the quick reply (`/r`), or `null` if the server has none.
- `channels`: the server's chat channels. Each has a `name`, the `pattern` of its lines, and how you talk in it:
  `switch`, a command sent once on opening it, for a server that keeps which channel you are in, or `prefix`, put
  before each message (`/sc` for a command, `!` for characters); neither, and it only shows lines. `news` is those of
  its lines that are in Global too, `apart` keeps the rest out of the compact and the game's chat, `whenSeen` hides it
  until a line comes, `servers` limits it to some of a network's servers. One named `Global`, with no pattern, says
  what Global sends. Nothing is sent that isn't listed for where you are.
- `filters`: kinds of lines it offers to hide; `replacements`: corrections to what you send.
- `actionBar`: server lines to show over the hotbar instead.
- `menus`: items for a player's right-click menu (`player`, with `{name}`) and # Server's (`server`), each a `label`
  and a `command`.
- `prompts`: requests the server makes in chat, shown as a banner with buttons.

Every field, with what it is for, is in
[`ServerPreset.kt`](../src/main/kotlin/dev/psst/server/ServerPreset.kt). A real pack, tested against real lines, is
[`packs/skyblock.net/`](../packs/skyblock.net/).

Rather than writing regexes by hand, you can right-click a player's line in the chat and choose Sort as › Teach
Psst this chat…. It writes a pack from that line.

## `scripts/`: scripts

Copy one to `config/psst/scripts/`, then run `/psst reload`.

- [`arena.js`](scripts/arena.js): a channel for a minigame's lines, a filter for its announcements, and listeners.
  It needs no permission.
- [`away.js`](scripts/away.js): after 10 minutes without you sending anything, a DM gets an answer saying you are away. It
  needs `send` and `notify`, which you allow in Settings › Plugins.
