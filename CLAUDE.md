# Parley

The Minecraft chat as a chat app, Discord-like: a sidebar of channels and DM tabs, the open channel's messages
grouped by sender with faces, a members list, player cards, filters, spam detection, history across sessions,
translation, alerts. Client mod: Fabric, Minecraft 1.19.2 to 26.4 (see Build), Mojang mappings, Kotlin (mixins in Java).
For players: `README.md`; the Modrinth page's text: `docs/modrinth.md`; example presets and scripts: `examples/`.

Brand, design system and conventions: https://claude.ai/artifact/6RqCf1CHdVzaHbAKCY2mgw

## Build, test, run

```sh
./gradlew build                                        # every game version, and parley-skyblock, with tests
./gradlew :1.21.11:build                               # one version: 1.19.2, 1.20.1, 1.21.1, 1.21.11, 26.4.1
./gradlew :1.20.1:test --tests 'dev.parley.ui.ChannelPaletteTest'
./gradlew :parley-skyblock:test                        # the skyblock.net preset against real lines
```

- Multi-version with Stonecutter (`settings.gradle.kts`, `stonecutter.gradle.kts`, per version
  `stonecutter.properties.toml`, the per-version build in `build.mc.gradle.kts`). `src/` is written for 1.20.1, the
  active version: keep it there when committing. What changed between versions is either a rewrite in
  `stonecutter.gradle.kts` (a moved class or name: `ResourceLocation`/`Identifier`, `GuiMessage`'s package and
  `gui.hud` in 26, a record's accessors), a helper in `compat/Game` (Kotlin) or Pane (`Input`, `PaneScreen`,
  `dev.pane.compat.GuiGraphics`, `Boxes`), or a `//? if` block. Mixins carry their blocks themselves: each handler a
  header per version, one body. Jars land in `versions/<v>/build/libs/`.
- CI (`.github/workflows/build.yml`): every version and parley-skyblock, against Pane's tag `v<pane_version>`
  (`gradle.properties`). A Parley change that needs a Pane change: bump Pane's version (its `gradle.properties` and
  `stonecutter.properties.toml`), tag it `v<version>`, push both, then set `pane_version` here. Never move a Pane tag.
- Pane comes from `mavenLocal()` (`dev.pane:pane:0.1.0+<v>`): after changing Pane, `cd ../pane && ./gradlew
  publishToMavenLocal`, then delete `.gradle/loom-cache/remapped_mods/remapped/dev/pane` here, or Loom keeps its
  remapped copy of the old one. Pane is bundled jar-in-jar.
- Not run in game yet on 1.19.2, 1.21.1, 1.21.11 or 26.4.1: they compile and pass the tests. Known gaps there:
  middle-click on the game's own chat (app off) finds no line on 1.19.2 and from 1.21.9 (`parley$messageAt`).
- `../skyblocknet-economy` takes this folder in as `:parley` and `skyblock/` as `:parley-skyblock`, on 1.20.1 only,
  through the plain `build.gradle` (which builds `src/` as it is). It is what gets played: its `dev/reload.sh` builds
  `skynet.jar` (which bundles Parley), installs it in the Modrinth profile
  `~/.local/share/ModrinthApp/profiles/Skyblock/mods` and hot-swaps it into a game started with JDWP on port 5005.
  Hot swap only changes method bodies: a new class, a new or changed mixin, a new field needs the game restarted.
- Tests are plain JUnit with no game running: keep logic worth testing in functions that take plain values
  (see `FilterSuggest`, `Ads.learn`, `ChannelPalette.score`, `MembersPanel.rankOf`).

## Releasing

`main` stays releasable; pushing a tag is the release (`.github/workflows/release.yml`).

1. Play it on the versions being shipped; add newly played ones to `PLAYED` in `.github/modrinth.py` (the others go to
   Modrinth as beta).
2. Set `mod_version` in `gradle.properties` and add its `## <version>` section to `CHANGELOG.md`. `0.x` for now: the
   middle number for features or changes to presets and settings, the last for fixes.
3. Commit, `git tag v<version>`, `git push origin main v<version>`.

`parley-skyblock` is only on the GitHub Release. Modrinth needs the repository's secret `MODRINTH_TOKEN` and variable
`MODRINTH_PROJECT`; without them that step is skipped.

## Rules

- **Parley knows no server.** A server is a preset file, never code: `parley/servers/<name>.json` in a mod's jar or
  in `config/parley/servers/` (a player's own wins over a mod's of the same name). Something a server needs that a
  preset can't say yet becomes a generic preset option (an example: `commands.switchAnswer`, `switchRefused`), not an
  `if` for that server and not its text in a regex here. skyblock.net's preset is the module `skyblock/`
  (mod `parley-skyblock`, the preset plus tests, no code); it bundles Parley, so installing it alone is enough.
- **Controls come from Pane** (`Hits`, `FlatField`, `FlatArea`, `PopupMenu`, `ScrollBar`, `Theme`...). A control two
  screens need goes into Pane first. Colors are `Theme` tokens, never raw hex.
- **No migration code.** A renamed config key, file or field is moved by hand on the machines that have it.
- **Mute never deletes**: muted players' messages are obscured or hidden from view (`muteMode`), still kept.
- Menus stay short: what is about a player goes on their card (`ProfileView`), not in menus.
- Settings: features that only add information start on; anything that sends a command, a sound or a
  notification starts off, and carries its tag in `ParleySettings` (`sends()`: a command or chat; `alerts()`: a
  sound, toast or notification; `online()`: text off this computer). Pages stay by topic. Labels say what you see. A row
  shows only its description's first sentence, the rest on hover: what matters most goes first. How something looks gets a
  preview, drawn by the code that draws the real thing (`ChatApp.preview`, `feedPreview`, `ChatFrame.preview`).
- New code in Kotlin, ktlint_official style, `java`/`javax`/`kotlin` imports last. Nothing runs ktlint in the build
  yet, and the code is written to about 160 columns, so only follow its non-wrapping rules (import order, one
  KDoc per declaration, blank line before a commented declaration).
- Mixins stay Java in `dev.parley.mixin`, listed in `parley.mixins.json`; their members are prefixed `parley$`.
  Mixins call into Kotlin `object`s (`@JvmStatic` on what they call); keep logic out of them.
- No em dash in UI text, comments or commit messages.
- Comments and KDoc in the codebase's own voice: say what a thing is or holds, as a phrase ("The open channel's
  messages, oldest first."), not "This function returns...". Say why when it isn't obvious.

- **Nothing is sent for a channel unless it is listed for where we are.** A preset's `channels` are read live, never
  copied into `parley.json`; `chatTabs` there are the player's own and their changes, which take a preset's place by
  name (`chat/ChannelScope`). Global is the channel named "Global". `switch` is sent once on opening, `prefix` before
  each message; a channel tied to some of a network's `servers` isn't there while the server is unknown.

## Layout

`src/main/kotlin/dev/parley/`

| Where | What |
|---|---|
| `Parley.kt` | Entry point. `profile()` picks the server's profile by address: a preset's, a plugin's, else `VanillaProfile`. |
| `ParleyConfig.kt` | `config/parley.json`. Data goes in `<game dir>/parley/`, per account in `parley/<uuid>/`. |
| `server/` | Presets: `ServerPreset` (the JSON's shape, documented field by field), `PresetProfile` (a preset as a `ServerProfile`), `Presets` (loading, saving), `PlayerLists` (which of a network's servers we are on). Where no preset knows the server: `VanillaProfile`, `GenericChat` (shapes most servers share, for players we have seen), and `PresetMaker` (a preset from a real line, what `ui/PresetScreen` writes). |
| `api/` | The plugin API: `ParleyApi`, `ParleyPlugin` (found by the `parley` entrypoint of a mod), `MenuItem`, `LineEvent`, and the two extension classes, `ServerProfile` (a server's chat) and `Channel` (a channel another mod adds). Public, no game or loader types; `Plugins` implements it and is the one place that asks the loader for entrypoints. |
| `script/` | Scripts: the `.js` files of `config/parley/scripts/`, on Rhino with no Java visible and a time limit per call (`Sandbox`). `Scripts` gives them a `parley` object of the API; what sends or shows something is allowed per script in `config/parley/scripts.json`, off by default. `/parley reload` reads them again. Example: `examples/scripts/`. |
| `chat/` | Logic, little drawing. `DmTabs` (tabs, channels, unread, what typed text is sent as), `ChannelScope` (which channels there are here), `ChatLine` (a parsed line), filters (`ChatFilters`, `FilterSuggest`, `ActionBarLines`, `Ads`, `ServerSenders`), memory (`History`/`HistoryStore` SQLite, `ChatHistory`, `Players`, `Profiles`, `Speakers`, `PacketSenders`: who a chat packet says sent a line), `Translate` (Ollama or DeepL), `Links` (addresses found in messages, made to open), `LinkPreviews` (a page's title, off by default), `DmAlerts`, `Prompts`, `Replacements`, `ChatKeys`. |
| `ui/` | Drawing. `ChatApp` (the open chat's message pane, and the compact feed while playing), `ChatTabBar` (sidebar), `MembersPanel`, `UserCards` (in `UserCard.kt`)/`ProfileView` (player cards), `ChannelPalette` (Ctrl+Space), `LinkCard` (where a hovered link goes), `TabList`/`TabListScreen` (player list), `ChatFrame` (where the app sits), dialogs (`FilterScreen`, `ChannelScreen`). |
| `compat/` | Settings (`ParleySettings`, in Pane's settings kit; no Cloth Config; its Plugins page lists the mods' plugins and each script with its permissions, written to `scripts.json`), Mod Menu, and `Game`: the game's chat, players, text and HUD asked the same way on every version. |
| `src/main/java/dev/parley/mixin/` | Hooks into `ChatScreen`, `ChatComponent`, `KeyboardHandler`, `MouseHandler`, the player list and command suggestions. |

## How the open chat fits together

- **Who gets input, in order.** Keys (`ChatScreenMixin.parley$cycleTabs`): Ctrl+Space toggles the palette; the open
  palette; a player card's text box; then, chat app on, Ctrl+F (search), the search or find box, Ctrl+C (selection),
  Page Up/Down; then Ctrl+Tab and Ctrl+1 to 9 for tabs. Typed characters go through `KeyboardHandlerMixin` before the
  screen (other mods, Chat Patches, replace `ChatScreen.charTyped`): a shortcut's own character is swallowed
  (`ChatKeys`), then the palette, a search box or a card's box take it. Clicks (`parley$clickTab`): palette, popup
  menu, cards, message pane, sidebar, members list. Sending: `Replacements`, then `DmTabs.outgoing` decides what the
  text is sent as (`/msg`, `/r`, a channel's prefix).
- **The header.** The three columns share one header (`ChatFrame.HEADER`): the server's name and the gear, the
  channel's name and Search, Find player, their boxes at `BOX_TOP`..`BOX_BOTTOM`, one line under it
  (`ChatFrame.headerLine`). The sidebar's list scrolls under its header.
- **Two looks** (`chatLook`). The app's, columns over the screen, is what the rest of this section describes. The game's
  (`ChatFrame.inGame()` while open, `gameLook()` open or not) is the game's own chat with more to it: the frame lies
  where the closed chat's lines are, `ChatTabBar.strip` puts the channels and DMs as tabs over them (the open one named, the others an icon, letter or face), no members list
  (Tab has it), the game's input where the game has it (`ChatApp.ownInput()` is false). Its lines are the closed
  chat's (`feedLine`, `feedGap`, `feedWidth`, `feedScale`), so opening the chat moves nothing: change both together. In a
  DM's tab they are without who it is to; out of Global, Global's latest lines are over the tabs (`ChatApp.peek`). Black as the
  game's options say (`gameBack`), text with its shadow, cards and menus as the game's tooltips (`Theme.tooltip`), no
  accent.
- **Message layouts** (`messageLayout`): grouped (a header with face, name and rank over a sender's run of messages),
  compact (`SMALL`: a small face, the text under the name at the pane's left) or one line each (`COMPACT`: the name before every message, wrapped
  lines under the text's start). With where the time is (`messageTime`) faces or not (`messageFaces`) and the sender's size (`messageNameSize`), they make the
  `MessageColumns`: change where things go there. `ChatApp.message` draws one, for the chat and the settings' preview.
  An empty line is kept as one line (`ChatApp.wrap`): the font wraps it to none.
- **Coordinates.** The app's columns are laid out as if the frame were the whole screen and drawn translated by
  `ChatFrame.x/y` (the frame is a centered window when `chatWindow` is on). `ChatApp`, `ChatTabBar` and
  `MembersPanel` get frame coordinates; cards, menus and the palette work in screen coordinates. `ChatApp` also
  scales its messages by the text size from the pane's bottom left: `sx`/`sy` map the mouse in, `screenX`/`screenY`
  map back out. Scissors take screen coordinates whatever the pose (`ChatFrame.scissor`).
- **The app's own look** is flat and dark over the dimmed game: see-through columns (`ChatFrame.panel`) a gap apart, no
  outlines, text with its shadow, the open channel's row raised with a bar of its color, unread counts yellow, channels by
  icon or letter (`ChatTabBar.mark`). Only the message window says what is open by its color (`ChatFrame.messagePanel`: a
  tint and a bar along its top; the input's edge); the lists stay neutral. Pane's controls are flat here:
  `Theme.gameLook` is on only while the chat is open in the game's look. No accent.
- **Snapped lists** (`chatWindowSnap`): the channels and the members at the screen's sides, the window only the messages.
  Both are drawn, clicked and scrolled between `ChatFrame.lists()` and `messages()`, which give them the screen as
  their frame; anything else asking `ChatFrame.x/y/w/h` gets the window.
- **Channels** have an icon (`ChannelIcon`: one of Pane's or an item) or a letter, and an order (`ChannelOrder`), dragged
  in the sidebar or the strip: a channel opens on letting go, not on the press. The open one's color tints the message window.
- **Layers.** Drawn in this order, later on top: message pane, sidebar, members list, the docked card, the hover
  card, a link's card, the popup menu, the palette. Overlays also translate z (the game's completion list 300, cards, menus and palette 400, the player list 500)
  so depth testing keeps them over anything drawn after them.
- **Hover doesn't go through.** When the mouse is on a card or the palette is open, the columns below are given a
  far-away mouse (`ChatScreenMixin`, `covered`). Anything new drawn over the columns must be added to that check.
- **Hand-drawn controls** register their click regions per frame in a Pane `Hits`, cleared at the start of each
  frame; the click handler asks it. Text boxes are Pane `FlatField`s placed each frame.
- **The hover card** (`UserCards.hovering(name, rect, side)`) is called each frame the mouse is on a name, with the
  name's screen rectangle. It opens touching the name and stays while the mouse is on the name or the card.

## Used by other mods

Other mods use the plugin API (`dev.parley.api`, see Layout): what they add (channels, menu items, listeners, a
server's chat) is registered there, and its state is in `api.Plugins`.

`../skyblocknet-economy` is a plugin (its glue, `SkyblockChat`, on the `parley` entrypoint) and also reaches past the
API, it and its core: `Parley` (`profile`, `settings`), `ChatLine`, `chat.Chat`, `DmTabs`, `DmAlerts`, `Prompts`,
`ParleySettings`, `PresetProfile`, `ServerPreset`, and from `ui`: `ChatApp`, `ChatTabBar` (`onlineDot`), `DmToast`,
`NameColors`. Changing any of these, or the API, is a change there too: build it
(`cd ../skyblocknet-economy && ./gradlew build`).

- Text into UI: what a server asks in chat lines and waits on (a teleport request) is a `Prompts.Prompt` (a banner
  with buttons in the open chat, a line in the DM widget); the mod that knows the lines hides them and shows one.
- Another mod's lines that look like chat but aren't a player's: `ParleyApi.ownLines`. Its own channel: a `Channel`.
