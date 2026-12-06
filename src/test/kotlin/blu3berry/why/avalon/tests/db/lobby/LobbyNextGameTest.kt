package blu3berry.why.avalon.tests.db.lobby

import blu3berry.why.avalon.api.errorhandling.exceptions.ConflictException
import blu3berry.why.avalon.mockdata.builders.LobbyBuilder
import blu3berry.why.avalon.model.db.UserRoleMap
import blu3berry.why.avalon.model.db.lobby.Lobby
import blu3berry.why.avalon.model.db.lobby.extensions.start
import blu3berry.why.avalon.model.enums.ROLE
import blu3berry.why.avalon.model.enums.SCORE
import blu3berry.why.avalon.model.enums.WINNER
import blu3berry.why.avalon.model.network.SingleVote
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LobbyNextGameTest {

    private val players = listOf("alice", "bob", "carol", "dave", "erin")

    /** A lobby whose first game has just ended, with [previousRoles] dealt in it. */
    private fun finishedLobby(
        previousRoles: List<UserRoleMap>,
        playersNow: List<String> = players,
        winner: WINNER = WINNER.GOOD,
    ): Lobby = LobbyBuilder("lobby_next_game")
        .info {
            started = true
            this.winner = winner
            scores = mutableListOf(SCORE.GOOD, SCORE.EVIL, SCORE.GOOD, SCORE.GOOD, SCORE.UNDECIDED)
            currentRound = 6
            currentAdventure = 4
            isAdventure = false
            king = "carol"
            failCounter = 2
            assassinHasGuessed = true
            playerSelectNum = 3
            playersName = playersNow.toMutableList()
        }
        .addVote { king = "carol"; chosen = mutableListOf("alice", "bob"); results = mutableListOf(SingleVote("alice", true)) }
        .addAdventureVote { king = "carol"; chosen = mutableListOf("alice", "bob") }
        .apply {
            selectionRound = 5
            userRoles = previousRoles.toMutableList()
        }
        .build()

    private val rolesWithArnoldDave = listOf(
        UserRoleMap("alice", ROLE.MERLIN),
        UserRoleMap("bob", ROLE.ASSASSIN),
        UserRoleMap("carol", ROLE.MORGANA),
        UserRoleMap("dave", ROLE.ARNOLD),
        UserRoleMap("erin", ROLE.PERCIVAL),
    )

    @Test
    fun `starting a finished lobby begins a fresh game with the same players`() {
        val lobby = finishedLobby(rolesWithArnoldDave)

        lobby.start()

        assertTrue(lobby.info.started)
        assertEquals(WINNER.NOT_DECIDED, lobby.info.winner)
        assertEquals(List(5) { SCORE.UNDECIDED }, lobby.info.scores)
        assertFalse(lobby.info.assassinHasGuessed)
        assertEquals(1, lobby.info.currentRound)
        assertEquals(0, lobby.info.currentAdventure)
        assertEquals(0, lobby.info.failCounter)
        assertFalse(lobby.info.isAdventure)
        assertEquals(players, lobby.info.playersName)
        assertEquals(1, lobby.selectionRound)
        // Placeholder + first round, exactly as for a first game.
        assertEquals(2, lobby.votes.size)
        assertTrue(lobby.votes[1].results.isEmpty())
        assertEquals(1, lobby.adventureVotes.size)
        assertEquals(players.toSet(), lobby.userRoles.map { it.userName }.toSet())
        assertEquals(5, lobby.userRoles.size)
    }

    @Test
    fun `starting a lobby whose game is still running is rejected`() {
        val lobby = finishedLobby(rolesWithArnoldDave, winner = WINNER.NOT_DECIDED)

        assertThrows<ConflictException> { lobby.start() }
    }

    @Test
    fun `the previous Arnold is the first king of the next game`() {
        val lobby = finishedLobby(rolesWithArnoldDave)

        lobby.start()

        assertEquals("dave", lobby.info.king)
        assertEquals("dave", lobby.votes[1].king)
    }

    @Test
    fun `if the previous Arnold left the lobby the usual first king is used`() {
        val lobby = finishedLobby(rolesWithArnoldDave, playersNow = listOf("alice", "bob", "carol", "erin", "frank"))

        lobby.start()

        assertEquals("alice", lobby.info.king)
    }

    @Test
    fun `without an Arnold in the previous game the usual first king is used`() {
        val lobby = finishedLobby(rolesWithArnoldDave.map { if (it.role == ROLE.ARNOLD) it.copy(role = ROLE.SERVANT_OF_ARTHUR) else it })

        lobby.start()

        assertEquals("alice", lobby.info.king)
    }

    @Test
    fun `Arnold has no power in the game where he holds the role`() {
        val lobby = LobbyBuilder("lobby_first_game")
            .info {
                started = false
                playersName = players.toMutableList()
            }
            .settings { arnold = true }
            .apply {
                votes = mutableListOf()
                adventureVotes = mutableListOf()
            }
            .build()

        lobby.start()

        val arnold = lobby.userRoles.single { it.role == ROLE.ARNOLD }
        assertFalse(arnold.role.isEvil)
        assertEquals("alice", lobby.info.king)
    }
}
