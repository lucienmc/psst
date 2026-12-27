// What a pack's and a script's `psst` object offers, for your editor. Psst writes this file at each start: don't
// edit it. In a regex, /literals/ have no named groups here: use String.raw`(?<name>\w+)` for those.

/** A regex, as a `/literal/` or a string (`String.raw` saves doubling backslashes). */
type Regex = string | RegExp;

/** Takes back what was set up. */
type Cancel = () => void;

interface PsstPack {
  /** What tells it from the others; yours takes a mod's place by it. The folder's name if not said. */
  id?: string;
  /** What it is called where it is shown. */
  name?: string;
  version?: string;
  /** The pack format it is written for: 1. */
  format?: 1;
  /** Used while the server's address contains any of these; `["*"]` is every server and singleplayer. */
  addresses: string[];
  /** What its code asks to do, granted when the pack is accepted: send commands and chat, write in your chat. */
  permissions?: ("send" | "notify")[];
}

/** Regexes on a line without its formatting, with the groups `name`, `message` and, if it has one, `rank`. */
interface PsstChat {
  /** A DM you sent. */
  sent?: Regex;
  /** A DM you got. */
  dm?: Regex;
  /** A player's chat. A line none of the three finds is the server's own. */
  line?: Regex;
}

/** Commands without the "/"; `{name}` is the player's. */
interface PsstCommands {
  /** Before a DM's text. Default "msg {name} ". */
  dm?: string;
  /** The quick reply ("r "); leave out if there is none. */
  reply?: string;
  /** Run when you ignore a player. */
  ignore?: string;
  /** Characters a message holds at most. Default 256. */
  maxLength?: number;
  /** The server drops a lone `"` from a DM: each one is sent doubled. */
  doubleQuotes?: boolean;
  /** The server's answer to a channel switch, kept out of the chat. */
  switchAnswer?: Regex;
  /** Its refusal of a switch, the command in the group `command`: not sent there again. */
  switchRefused?: Regex;
}

/** A channel of the server's. One named "Global", with no pattern, says what Global sends. */
interface PsstChannel {
  name: string;
  /** A letter or two standing for it. */
  short?: string;
  /** Its lines. */
  pattern?: Regex;
  /** A command without the "/", sent once on opening it. */
  switch?: string;
  /** Put before each message typed in it: a command ("/trade"), else characters ("!"). */
  prefix?: string;
  /** Of its lines, those that are in Global too. */
  news?: Regex;
  /** The rest of its lines are out of everything else, the compact chat and the game's too. */
  apart?: boolean;
  /** Not there until a line of its has come. */
  whenSeen?: boolean;
  /** Some of a network's servers only, comma-separated. */
  servers?: string;
  color?: "blue" | "green" | "yellow" | "orange" | "teal" | "gold" | "purple" | "red";
  icon?: string;
  /** An unread badge. Default true. */
  badge?: boolean;
  enabled?: boolean;
}

/** A menu item that sends a command, `{name}` the player's in a player's menu. */
interface PsstMenuItem {
  label: string;
  command: string;
  /** A short glyph. */
  icon?: string;
  /** Drawn as something to think twice about. */
  danger?: boolean;
}

/** What a server asks in chat lines and waits on, shown as a banner with buttons instead. */
interface PsstRequest {
  title: string;
  /** Its first line, the group `name` who asks; `text` is what the banner says, with `{name}`. */
  asks: { pattern: Regex; text: string }[];
  /** The lines that come with it. */
  follow?: Regex[];
  /** The line saying how long it stands, in the group `seconds`. */
  timeout?: Regex;
  /** How long it stands otherwise. Default 120. */
  seconds?: number;
  /** The server's word that it is over. */
  done?: Regex[];
  buttons: { label: string; command: string; primary?: boolean }[];
}

interface PsstLine {
  /** The line without formatting. */
  text: string;
  /** Whether a player wrote it: then name, rank and message are told. */
  player: boolean;
  name?: string;
  rank?: string;
  message?: string;
  dm: boolean;
  /** A DM you sent. */
  sent: boolean;
}

/** A player as the server's player list has them. */
interface PsstPlayer {
  /** Their account's name. */
  name: string;
  /** As the list shows them, rank and all, without formatting. */
  displayName: string;
  team?: string;
  ping: number;
  favorite: boolean;
}

interface PsstGroup {
  /** The group's heading. */
  name: string;
  /** Its place among your groups, lowest first. Default 0. */
  order?: number;
  color?: "blue" | "green" | "yellow" | "orange" | "teal" | "gold" | "purple" | "red";
}

interface Psst {
  // ---- declared, in a pack's pack.js only

  /** Who the pack is. Required. */
  pack(pack: PsstPack): void;
  /** How the server's lines read. */
  chat(chat: PsstChat): void;
  /** What Psst sends for you there. */
  commands(commands: PsstCommands): void;
  /** A kind of line you can hide; off until turned on with `enabled: false`. */
  filter(filter: { name: string; pattern: Regex; enabled?: boolean }): void;
  /** "regex => replacement", applied to what you send. */
  replace(rule: string): void;
  /** Server lines shown over the hotbar instead of in the chat. */
  actionBar(pattern: Regex): void;
  /** A banner with buttons for what the server asks. */
  request(request: PsstRequest): void;
  /** A player's line that is the server's after all, told by its message, from no one in the player list. */
  serverLines(lines: { fromStrangers?: Regex }): void;
  /** Which of a network's servers we are on, from player lists it publishes at `url` (`{server}` in it). */
  servers(servers: { url: string; names: string[]; players?: string; updated?: string }): void;

  // ---- in a pack or a script

  /** In a pack: one of the server's channels. In a script: a channel of the lines `pattern` finds. */
  channel(channel: PsstChannel): void;
  /** A menu item on a player that sends a command (declared, in a pack). */
  playerMenu(item: PsstMenuItem): void;
  /** A menu item on a player that runs `run` with their name. */
  playerMenu(label: string, run: (name: string) => void): void;
  /** An item of # Server's menu that sends a command (declared, in a pack). */
  serverMenu(item: PsstMenuItem): void;
  /** An item of # Server's menu that runs `run`. */
  serverMenu(label: string, run: () => void): void;

  /**
   * Groups the members panel and the Tab list. Return nothing to leave a player to their rank. Your groups come above
   * the ranks; favorites stay on top and who is offline at the bottom. Asked again when their name or team changes,
   * or a few seconds on.
   */
  group(of: (player: PsstPlayer) => PsstGroup | void): void;
  /** Hides the lines `pattern` finds. */
  hide(pattern: Regex): void;
  /** Each line of the chat, as it comes. */
  onLine(run: (line: PsstLine) => void): void;
  /** Each DM you get, but a muted player's. */
  onDm(run: (from: string, message: string) => void): void;
  /** Each chat message you send. */
  onSent(run: () => void): void;
  /** `/name args` typed in the chat runs `run`, and isn't sent to the server. */
  command(name: string, run: (args: string) => void): void;
  /** A banner with buttons; what it returns takes it away. */
  prompt(prompt: {
    title?: string;
    text?: string;
    /** A player's name, for their face. */
    face?: string;
    /** How long it stands; until answered without. */
    seconds?: number;
    buttons?: { label: string; primary?: boolean; run?: () => void }[];
  }): Cancel;
  /** `run` in `ms` milliseconds, 250 at least. */
  after(ms: number, run: () => void): Cancel;
  /** `run` every `ms` milliseconds, 250 at least. */
  every(ms: number, run: () => void): Cancel;
  /** Keeps a string between sessions, 64 KB a script. */
  save(key: string, value: string): void;
  load(key: string): string | undefined;
  /** A toggle in Settings › Plugins; what it returns gives its value. */
  setting(key: string, label?: string, start?: boolean): () => boolean;
  /** The server's address and which of its network you are on; nothing off a server. */
  server(): { address: string; subServer?: string } | undefined;
  /** To the game's log. */
  log(text: unknown): void;
  /** A line only you see. Needs the "notify" permission. */
  notify(text: string): void;
  /** Sends as if typed, a command or chat. Needs the "send" permission. */
  send(text: string): void;
}

declare const psst: Psst;
