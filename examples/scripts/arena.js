// A channel for a minigame's lines, a filter for its announcements, and a reaction to a DM.
// Copy to config/psst/scripts/ and run /psst reload. Nothing here needs permission except psst.notify.

psst.channel({
  name: "Arena",
  short: "A",
  pattern: "^\\[Arena\\] ",     // the lines it owns, formatting stripped
  news: "has won the arena",    // these also stay in the main chat
});

psst.hide("^\\[Vote\\] ");     // kept out of the chat, like a filter of the settings'

psst.onDm(function (from, message) {
  psst.log(from + " sent a DM: " + message);
  // psst.notify("DM from " + from);   // allow "notify" for this file in config/psst/scripts.json first
});

psst.onLine(function (line) {
  if (line.player && line.message && line.message.indexOf("gg") === 0) {
    psst.log(line.name + " said gg");
  }
});
