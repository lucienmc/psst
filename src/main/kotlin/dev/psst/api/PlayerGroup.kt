package dev.psst.api

/**
 * A player as the server's player list has them, for [PsstApi.groupPlayers]: [name] the account's, [displayName] as
 * the list shows it (rank and all, formatting stripped), [team] the server's for them, [ping] in ms, [favorite] one
 * of yours.
 */
class ListedPlayer(val name: String, val displayName: String, val team: String?, val ping: Int, val favorite: Boolean)

/**
 * A group of the members panel's and the player list's: its [name]; [order] places it among the others given, lowest
 * first; [color] one of a channel's colors by name ("red"), or "" for the players' own.
 */
class PlayerGroup(val name: String, val order: Int = 0, val color: String = "")
