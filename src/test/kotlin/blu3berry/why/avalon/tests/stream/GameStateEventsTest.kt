package blu3berry.why.avalon.tests.stream

import blu3berry.why.avalon.api.errorhandling.exceptions.ConflictException
import blu3berry.why.avalon.dal.events.GameStateChanged
import blu3berry.why.avalon.dal.repository.LobbyRepository
import blu3berry.why.avalon.dal.services.GameService
import blu3berry.why.avalon.dal.services.LobbyService
import blu3berry.why.avalon.dal.services.RandomizeService
import blu3berry.why.avalon.mockdata.builders.LobbyBuilder
import blu3berry.why.avalon.model.db.UserRoleMap
import blu3berry.why.avalon.model.db.lobby.Lobby
import blu3berry.why.avalon.model.enums.ROLE
import blu3berry.why.avalon.model.enums.SCORE
import blu3berry.why.avalon.model.enums.WINNER
import blu3berry.why.avalon.model.network.AssassinGuess
import blu3berry.why.avalon.model.network.SingleVote
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.context.ApplicationEventPublisher

/** Every state-changing action announces the change once, after saving; a rejected action announces nothing. */
class GameStateEventsTest {

    private val repo = mock(LobbyRepository::class.java)
    private val published = mutableListOf<Any>()
    private val events = ApplicationEventPublisher { published += it }
    private val gameService = GameService(repo, events)
    private val lobbyService = LobbyService(RandomizeService(), repo, events)

    private val five = mutableListOf("p1", "p2", "p3", "p4", "p5")

    private fun stored(lobby: Lobby): Lobby = lobby.also { `when`(repo.findLobbyByLobbyCode(it.lobbyCode)).thenReturn(it) }

    private fun assertAnnounced(code: String) = assertEquals(listOf<Any>(GameStateChanged(code)), published)

    @Test
    fun `start announces`() {
        stored(LobbyBuilder("g").info { started = false; playersName = five.toMutableList() }.build())

        lobbyService.startLobby("g")

        assertAnnounced("g")
    }

    @Test
    fun `play again announces`() {
        stored(
            LobbyBuilder("g")
                .info { started = true; winner = WINNER.GOOD; assassinHasGuessed = true; playersName = five.toMutableList(); currentRound = 6 }
                .apply { userRoles = five.mapIndexed { i, p -> UserRoleMap(p, if (i == 0) ROLE.ASSASSIN else ROLE.SERVANT_OF_ARTHUR) }.toMutableList() }
                .build()
        )

        lobbyService.startLobby("g")

        assertAnnounced("g")
    }

    @Test
    fun `team pick announces`() {
        stored(
            LobbyBuilder("g")
                .info { king = "p1"; currentRound = 1; playersName = five.toMutableList() }
                .addVote { king = "p1"; chosen = mutableListOf(); results = mutableListOf() }
                .build()
        )

        gameService.select("g", listOf("p2", "p3"), "p1")

        assertAnnounced("g")
    }

    @Test
    fun `team vote announces`() {
        stored(
            LobbyBuilder("g")
                .info { king = "p1"; currentRound = 1; playersName = five.toMutableList() }
                .addVote { king = "p1"; chosen = mutableListOf("p2", "p3"); results = mutableListOf() }
                .build()
        )

        gameService.vote("g", SingleVote("p1", true))

        assertAnnounced("g")
    }

    @Test
    fun `quest vote announces`() {
        stored(
            LobbyBuilder("g")
                .info { isAdventure = true; currentAdventure = 1; playersName = five.toMutableList() }
                .addAdventureVote { king = "p1"; chosen = mutableListOf("p2", "p3"); results = mutableListOf() }
                .build()
        )

        gameService.adventureVote("g", SingleVote("p2", true))

        assertAnnounced("g")
    }

    @Test
    fun `assassin guess announces`() {
        stored(
            LobbyBuilder("g")
                .info {
                    scores = mutableListOf(SCORE.GOOD, SCORE.EVIL, SCORE.GOOD, SCORE.GOOD, SCORE.UNDECIDED)
                    king = "p1"; currentRound = 1; currentAdventure = 4; playersName = five.toMutableList()
                }
                .addVote { king = "p1" }
                .apply { userRoles = mutableListOf(UserRoleMap("p1", ROLE.ASSASSIN), UserRoleMap("p2", ROLE.MERLIN)) }
                .build()
        )

        gameService.guess("g", AssassinGuess("p2"), "p1")

        assertAnnounced("g")
    }

    @Test
    fun `join and leave announce`() {
        stored(LobbyBuilder("g").info { started = false; playersName = mutableListOf("p1") }.build())

        lobbyService.joinLobby("g", "p2")
        lobbyService.leaveLobby("g", "p2")

        assertEquals(listOf<Any>(GameStateChanged("g"), GameStateChanged("g")), published)
    }

    @Test
    fun `a rejected action announces nothing`() {
        stored(
            LobbyBuilder("g")
                .info { king = "p1"; currentRound = 1; playersName = five.toMutableList() }
                .addVote { king = "p1"; chosen = mutableListOf(); results = mutableListOf() }
                .build()
        )

        assertThrows<ConflictException> { gameService.select("g", listOf("p2", "p3"), "p2") }

        assertEquals(emptyList<Any>(), published)
    }
}
