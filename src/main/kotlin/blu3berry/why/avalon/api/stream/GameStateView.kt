package blu3berry.why.avalon.api.stream

import blu3berry.why.avalon.dal.interfaces.IGameService
import blu3berry.why.avalon.model.network.Info
import org.springframework.stereotype.Component

/** Builds the game state that one player sees. Every stream event is built through this, per subscriber. */
fun interface GameStateView {
    fun forPlayer(lobbyCode: String, username: String): Info
}

/**
 * Same code path as `GET /game/{lobbyCode}`. [Info] carries no role knowledge today, so every
 * player's view is the same document; role knowledge stays on `GET /game/{lobbyCode}/character`.
 * Anything per-player added to the stream later must be built here, from [username].
 */
@Component
class GameInfoStateView(private val gameService: IGameService) : GameStateView {
    override fun forPlayer(lobbyCode: String, username: String): Info = gameService.getGameInfo(lobbyCode)
}
