// A pack for a made-up server with lines like "[VIP] Bob: hi" and DMs like "[Bob -> me] hi".
const re = String.raw; // so a regex needs no doubled backslashes

psst.pack({ id: "example", name: "Example Network", version: "1", addresses: ["play.example.net", "example.net"] });

psst.chat({
  sent: re`^\[me -> (?<name>\w+)\] (?<message>.*)$`,
  dm: re`^\[(?<name>\w+) -> me\] (?<message>.*)$`,
  line: re`^(?:\[(?<rank>[^\]]+)\] )?(?<name>\w+): (?<message>.*)$`,
});

psst.commands({ dm: "msg {name} ", reply: "r ", ignore: "ignore {name}", maxLength: 256 });

psst.channel({ name: "Local", short: "L", pattern: re`^\[L\] `, switch: "local" });
psst.channel({ name: "Staff", short: "S", pattern: re`^\[Staff\] `, prefix: "/sc" });

psst.filter({ name: "Auto announcements", pattern: re`^\[Announcement\] `, enabled: true });
psst.actionBar(re`^Teleporting\.\.\.`);

psst.playerMenu({ label: "Visit their home", command: "home visit {name}", icon: "~" });
psst.serverMenu({ label: "Spawn", command: "spawn" });

psst.request({
  title: "Teleport request",
  asks: [{ pattern: re`^(?<name>\w+) has requested to teleport to you\.$`, text: "{name} wants to teleport to you" }],
  follow: [re`^To accept, type /tpaccept\.$`],
  done: [re`^Teleport request (accepted|denied)\.$`],
  buttons: [
    { label: "Deny", command: "tpdeny" },
    { label: "Accept", command: "tpaccept", primary: true },
  ],
});

// the members panel and the Tab list: staff in a group of their own, the rest by rank as usual
psst.group((player) => {
  if (player.displayName.startsWith("[Admin]")) return { name: "Staff", color: "red" };
});
