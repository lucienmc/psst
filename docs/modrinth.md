# Modrinth page

What to put on the project's Modrinth page. The description below is Markdown, ready to paste.

- **Name:** Psst
- **URL slug:** `psst`
- **Summary** (the one line under the name): Minecraft's chat as a chat app: channels, DM tabs, a members list,
  player cards, filters, history and translation.
- **Categories:** Social, Utility. **Environment:** client only.
- **Loaders:** Fabric. **Versions:** 1.19.2, 1.20.1, 1.21 to 1.21.1, 1.21.11, 26.4. Each one gets its own jar, from
  `versions/<version>/build/libs/`.
- **Dependencies:**
  - Fabric API (required)
  - Fabric Language Kotlin (required)
  - Mod Menu (optional)
- **License:** MIT. **Source:** the GitHub repository.
- **Gallery:** take a screenshot of each of these:
  - the open chat on a busy server;
  - "One line each" messages;
  - a player's card;
  - the Ctrl+Space palette;
  - the compact chat and the DM widget while playing;
  - the settings.

---

**Minecraft's chat as a chat app.**

- Channels and DM tabs with unread counts. Ctrl+Space jumps to any of them.
- Messages grouped by sender, with faces, rank colors and times.
- A members list, and a card for each player: nickname, note, mute.
- Filters and spam detection. Muting and filtering never delete anything.
- Search, and history kept across sessions.
- DM toasts, desktop notifications and sounds.
- Translation on right-click, with your own DeepL key.
- Two looks: an app over the screen, or the game's own chat with tabs.

It reads common chat formats. For a server it can't read, right-click a line, then Sort as › Teach Psst this chat.
A server pack, a folder or zip of JavaScript you drop in, adds a server's channels, filters, menus and requests, after
showing you what it sends. Sandboxed scripts and a plugin API add the rest.

Anything that sends a command, plays a sound or notifies you is off until you turn it on.

*Only 1.20.1 has been played. If something looks wrong on another version, please open an issue.*
