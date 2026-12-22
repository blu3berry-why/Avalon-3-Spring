package blu3berry.why.avalon.dal.services

import blu3berry.why.avalon.api.errorhandling.exceptions.ConflictException
import blu3berry.why.avalon.dal.events.GameStateChanged
import blu3berry.why.avalon.dal.interfaces.ILobbyOperations
import blu3berry.why.avalon.dal.interfaces.ILobbyService
import blu3berry.why.avalon.dal.repository.LobbyRepository
import blu3berry.why.avalon.model.db.lobby.Lobby
import blu3berry.why.avalon.model.db.lobby.extensions.start
import blu3berry.why.avalon.model.enums.SCORE
import blu3berry.why.avalon.model.network.Info
import blu3berry.why.avalon.model.network.Settings
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service


@Service
class LobbyService(
    val randomizeService: RandomizeService,
    override val lobbyRepository: LobbyRepository,
    private val events: ApplicationEventPublisher,
    )
    : ILobbyOperations, ILobbyService
{

    override fun getLobbySettings(lobbyCode: String): Settings = lobbyByCode(lobbyCode).settings

    override fun getPlayerNames(lobbyCode: String): MutableList<String> = lobbyByCode(lobbyCode).info.playersName

    override fun joinLobby(lobbyCode: String, username: String) : Boolean{
        val lobby = lobbyByCode(lobbyCode)
        if (!lobby.info.playersName.contains(username)){
            // A player added after Start has no role, so GET /game/{code}/character would 500.
            // Rejoin of a player already in the lobby stays allowed.
            if (lobby.info.started) ConflictException.Throw("Game has already started")
            lobby.info.playersName.add(username)
        }
        lobbyRepository.save(lobby)
        events.publishEvent(GameStateChanged(lobby.lobbyCode))
        return true
    }

    override fun leaveLobby(lobbyCode: String, username: String) : Boolean{
        val lobby = lobbyByCode(lobbyCode)
        if (lobby.info.playersName.contains(username)){
            lobby.info.playersName.remove(username)
        }
        lobbyRepository.save(lobby)
        events.publishEvent(GameStateChanged(lobby.lobbyCode))
        return true
    }

    override fun startLobby(lobbyCode: String){
        val lobby = lobbyByCode(lobbyCode)
            lobby.start()
        lobbyRepository.save(lobby)
        // Covers both the first start and "play again" on a finished game.
        events.publishEvent(GameStateChanged(lobby.lobbyCode))
    }

    override fun updateSettings(lobbyCode: String, settings: Settings){
        lobbyByCode(lobbyCode).apply {
            this.settings = settings
            lobbyRepository.save(this)
        }
    }

    override fun createLobby(): Lobby {
        val lobby  =  Lobby(
            _id = null,
            lobbyCode = randomizeService.sixCharStr(),
            info = Info(
                started = false,
                scores = mutableListOf(SCORE.UNDECIDED, SCORE.UNDECIDED, SCORE.UNDECIDED, SCORE.UNDECIDED, SCORE.UNDECIDED),
                currentRound = 0,
                isAdventure = false,
                currentAdventure = 0,
                king = null,
                selectedForAdventure = mutableListOf(),
                playersName = mutableListOf(),
            ),
            settings = Settings(
                assassin = false,
                mordred = false,
                morgana = false,
                oberon = false,
                percival = false,
                arnold = false,
            ),
            votes = mutableListOf(),
            userRoles = mutableListOf(),
            adventureVotes = mutableListOf(),
        )

        this.lobbyRepository.save(lobby)
        return lobby
    }
}