package blu3berry.why.avalon.tests.db.lobby

import blu3berry.why.avalon.api.errorhandling.exceptions.ConflictException
import blu3berry.why.avalon.mockdata.builders.LobbyBuilder
import blu3berry.why.avalon.model.db.UserRoleMap
import blu3berry.why.avalon.model.db.lobby.Lobby
import blu3berry.why.avalon.model.db.lobby.extensions.assassinGuess
import blu3berry.why.avalon.model.db.lobby.extensions.select
import blu3berry.why.avalon.model.db.lobby.extensions.vote
import blu3berry.why.avalon.model.db.lobby.extensions.voteOnAdventure
import blu3berry.why.avalon.model.enums.ROLE
import blu3berry.why.avalon.model.enums.SCORE
import blu3berry.why.avalon.model.enums.WINNER
import blu3berry.why.avalon.model.network.SingleVote
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LobbyAssassinGuessTest {

    private val players = mutableListOf("assassin", "merlin", "percival", "servant", "morgana")

    private fun lobby(
        scores: MutableList<SCORE> = mutableListOf(SCORE.GOOD, SCORE.EVIL, SCORE.GOOD, SCORE.GOOD, SCORE.UNDECIDED),
        assassinHasGuessed: Boolean = false,
        winner: WINNER = WINNER.NOT_DECIDED,
    ): Lobby = LobbyBuilder("lobby_assassin")
        .info {
            this.scores = scores
            this.assassinHasGuessed = assassinHasGuessed
            this.winner = winner
            king = "merlin"
            currentRound = 1
            currentAdventure = 4
            playersName = players.toMutableList()
        }
        .addVote { king = "merlin" }
        .apply {
            userRoles = mutableListOf(
                UserRoleMap("assassin", ROLE.ASSASSIN),
                UserRoleMap("merlin", ROLE.MERLIN),
                UserRoleMap("percival", ROLE.PERCIVAL),
                UserRoleMap("servant", ROLE.SERVANT_OF_ARTHUR),
                UserRoleMap("morgana", ROLE.MORGANA),
            )
        }
        .build()

    @Test
    fun `the assassin finding Merlin makes evil win`() {
        val lobby = lobby()

        lobby.assassinGuess("merlin", "assassin")

        assertEquals(WINNER.EVIL, lobby.info.winner)
        assertTrue(lobby.info.assassinHasGuessed)
    }

    @Test
    fun `the assassin missing Merlin makes good win`() {
        val lobby = lobby()

        lobby.assassinGuess("percival", "assassin")

        assertEquals(WINNER.GOOD, lobby.info.winner)
        assertTrue(lobby.info.assassinHasGuessed)
    }

    @Test
    fun `a player who is not the assassin cannot guess`() {
        val lobby = lobby()

        assertThrows<ConflictException> { lobby.assassinGuess("merlin", "morgana") }

        assertEquals(WINNER.NOT_DECIDED, lobby.info.winner)
        assertFalse(lobby.info.assassinHasGuessed)
    }

    @Test
    fun `the assassin cannot guess before good has three successes`() {
        val lobby = lobby(scores = mutableListOf(SCORE.GOOD, SCORE.GOOD, SCORE.UNDECIDED, SCORE.UNDECIDED, SCORE.UNDECIDED))

        assertThrows<ConflictException> { lobby.assassinGuess("merlin", "assassin") }

        assertEquals(WINNER.NOT_DECIDED, lobby.info.winner)
    }

    @Test
    fun `the assassin cannot guess a second time`() {
        val lobby = lobby()
        lobby.assassinGuess("percival", "assassin")

        assertThrows<ConflictException> { lobby.assassinGuess("merlin", "assassin") }

        assertEquals(WINNER.GOOD, lobby.info.winner)
    }

    @Test
    fun `the assassin cannot guess once evil has already won`() {
        val lobby = lobby(winner = WINNER.EVIL)

        assertThrows<ConflictException> { lobby.assassinGuess("merlin", "assassin") }
    }

    @Test
    fun `guessing a name that is not in the game is rejected and the assassin may guess again`() {
        val lobby = lobby()

        assertThrows<ConflictException> { lobby.assassinGuess("nobody", "assassin") }
        assertFalse(lobby.info.assassinHasGuessed)

        lobby.assassinGuess("merlin", "assassin")
        assertEquals(WINNER.EVIL, lobby.info.winner)
    }

    @Test
    fun `team votes are rejected during the assassin phase`() {
        val lobby = lobby()

        assertThrows<ConflictException> { lobby.vote(SingleVote("servant", true)) }

        assertTrue(lobby.votes[1].results.isEmpty())
    }

    @Test
    fun `team selection is rejected during the assassin phase`() {
        val lobby = lobby()

        assertThrows<ConflictException> { lobby.select(listOf("merlin", "servant"), "merlin") }
    }

    @Test
    fun `quest votes are rejected during the assassin phase`() {
        val lobby = lobby().apply { info.isAdventure = true }

        assertThrows<ConflictException> { lobby.voteOnAdventure(SingleVote("merlin", true)) }
    }

    @Test
    fun `team votes are rejected once the game has a winner`() {
        val lobby = lobby(assassinHasGuessed = true, winner = WINNER.GOOD)

        assertThrows<ConflictException> { lobby.vote(SingleVote("servant", true)) }
    }
}
