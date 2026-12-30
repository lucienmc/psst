# Changelog

One section per release, `## <version>`, the newest first: what a player would notice. The release workflow puts it on
the GitHub Release and on Modrinth.

## 0.4.0

- The game's own private messages (`/msg`) are no longer gray and italic, in Psst and in the game's chat.
- Fixed on 26: Ctrl+1 to 9 switch tabs, Ctrl+C copies the selected messages, and right Shift no longer counts as Ctrl.
- Lines where another player says your name are highlighted, on any server. A toast, a sound and a desktop
  notification for them can be turned on, and other names you go by added (settings, Chat page).
- History can be shared between profiles and game versions: turn on "Share history between game folders" in each.
- While playing and in the game's look, chat reads "Name: message" instead of "<Name> message".

## 0.3.0

- Emoji symbols as ❤ and ★: type `:name` for a list, or open the picker with Ctrl+E or the face at the input's end. It
  can be turned off in the settings, for a server with its own `:name:` codes.
- Name colors and offline players are remembered per server, so one server's no longer show on another. Those
  remembered until now are forgotten once.

## 0.2.1

- On 1.21.11 and 26.4.1, the channel list, the members list and the player list (Tab) are no longer cut off.

## 0.2.0

- Packs and scripts can group players (`psst.group`) in the members list and the player list (Tab).
- The player list (Tab) groups players by rank, as the members list does.

## 0.1.0

First release.

- The chat as a chat app: channels, DM tabs, a members list and player cards, in two looks.
- Filters, spam detection, history across sessions, alerts and translation (DeepL).
- Server packs in JavaScript (a folder or zip with a `pack.js`: chat formats, channels, filters, menus, requests and
  code of its own), for one server or all, showing what they send before you accept them.
- Scripts, with completion and docs in VS Code, and a plugin API.
- skyblock.net's pack as a zip with this release.
- Built for Minecraft 1.19.2, 1.20.1, 1.21.1, 1.21.11 and 26.4. Only 1.20.1 has been played so far.
