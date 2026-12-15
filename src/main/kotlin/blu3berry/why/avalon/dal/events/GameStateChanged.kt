package blu3berry.why.avalon.dal.events

/**
 * Published by the services after an action has changed and saved a lobby's game state.
 * The game-state SSE stream listens for it and pushes a fresh view to every subscriber.
 */
data class GameStateChanged(val lobbyCode: String)
