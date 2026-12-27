// skyblock.net's chat, as Psst reads it.
const re = String.raw;

psst.pack({ id: "skyblock.net", name: "skyblock.net", version: "1", addresses: ["skyblock.net"] });

psst.chat({
  sent: re`^\[me -> (?:\[[^\]]*\] )*(?<name>\.?\w+)(?:@[\w-]+)?\] (?<message>.*)$`,
  dm: re`^\[(?<rank>(?:\[[^\]]*\] )*)(?<name>\.?\w+)(?:@[\w-]+)? -> me\] (?<message>.*)$`,
  line: re`^(?<rank>(?:\[[^\]]*\] )*)(?<name>\.?\w+): (?<message>.*)$`,
});

psst.commands({
  dm: "msg {name} ",
  reply: "r ",
  ignore: "ignore {name}",
  doubleQuotes: true,
  switchAnswer: re`^Enabled .+ Chat\.`,
  switchRefused: re`^Hey! Sorry, but you can't use /(?<command>\S+) here\.`,
});

psst.serverLines({ fromStrangers: re`^\$` });

// which of the network's servers we are on, from the player lists it publishes
psst.servers({
  url: "https://api.skyblock.net/gamemode/{server}",
  names: ["economy", "skyblock", "mobarena"],
  players: "players",
  updated: "updateTs",
});

// ---- channels

psst.channel({ name: "Global", switch: "global", servers: "skyblock, economy" });
psst.channel({ name: "Local", short: "L", pattern: re`^\[L\] `, switch: "local", servers: "skyblock, economy" });
psst.channel({
  name: "Arena",
  short: "A",
  pattern: re`^\[(MobArena|Arbiter|Whisper|MA|Cataclysm|Arena|sb)\] `,
  news: re`^\[[^\]]+\] (☠ Boss down|Run over)`,
  apart: true,
  whenSeen: true,
  prefix: "/mobarenachat",
  color: "red",
  badge: false,
});

// ---- lines you can hide, off until turned on

const filter = (name, pattern) => psst.filter({ name, pattern, enabled: false });
filter("Votes", re`^\[Vote\] \S+ (voted at |was .*lucky and received )`);
filter("Raffle", re`^(\[SBRaffle\] (?!You )|\[Skyblock\] (Enter the (SB|Skyblock) Raffle|Purchase .*[Rr]affle [Tt]icket))`);
filter("Island welcome", re`^=+ Welcome to \S+'s Island =+$`);
filter("Mob Arena", re`^\[MobArena\] \S+ arena (is starting in \d+ mins?|has begun|has now ended)! /mobarena$`);
filter("SkyWars", re`^\[SkyWars\] `);

// ---- teleport requests, a banner with buttons

psst.request({
  title: "Teleport request",
  asks: [
    { pattern: re`^(?<name>\.?\w+) has requested that you teleport to them\.$`, text: "{name} wants you to teleport to them" },
    { pattern: re`^(?<name>\.?\w+) has requested to teleport to you\.$`, text: "{name} wants to teleport to you" },
  ],
  follow: [re`^To teleport, type /tpaccept\.$`, re`^To deny this request, type /tpdeny\.$`],
  timeout: re`^This request will timeout after (?<seconds>\d+) seconds?\.$`,
  seconds: 120,
  done: [re`^Teleport request (accepted|denied)\.$`],
  buttons: [
    { label: "Deny", command: "tpdeny" },
    { label: "Accept", command: "tpaccept", primary: true },
  ],
});
