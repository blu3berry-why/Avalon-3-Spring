package blu3berry.why.avalon.tests.stream

import blu3berry.why.avalon.api.errorhandling.exceptions.ResourceNotFoundException
import blu3berry.why.avalon.api.stream.GameInfoStateView
import blu3berry.why.avalon.api.stream.GameStateView
import blu3berry.why.avalon.dal.repository.LobbyRepository
import blu3berry.why.avalon.dal.services.GameService
import blu3berry.why.avalon.mockdata.builders.InfoBuilder
import blu3berry.why.avalon.mockdata.builders.LobbyBuilder
import blu3berry.why.avalon.model.db.UserRoleMap
import blu3berry.why.avalon.model.enums.ROLE
import blu3berry.why.avalon.model.network.Info
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.context.ApplicationEventPublisher

class GameStateStreamTest {

    /** Per-player fake view: the king field carries "<player>#<version>" so tests see whose view was sent. */
    private var version = 0
    private val view = GameStateView { lobbyCode, username ->
        if (lobbyCode == "missing") throw ResourceNotFoundException("no lobby")
        InfoBuilder().apply { king = "$username#$version" }.build()
    }
    private val stream = RecordingGameStateStream(view)

    private fun emitterOf(index: Int) = stream.emitters[index]

    @Test
    fun `subscribing sends the current state first`() {
        stream.subscribe("abc", "alice")

        assertEquals(listOf("alice#0"), emitterOf(0).states().map { it.king })
        assertEquals(1, emitterOf(0).sent.size, "nothing may precede the first state event")
    }

    @Test
    fun `an action pushes a fresh state to every subscriber of that game, each built for its own player`() {
        stream.subscribe("abc", "alice")
        stream.subscribe("abc", "bob")
        stream.subscribe("other", "carol")

        version = 1
        stream.publish("abc")

        assertEquals(listOf("alice#0", "alice#1"), emitterOf(0).states().map { it.king })
        assertEquals(listOf("bob#0", "bob#1"), emitterOf(1).states().map { it.king })
        assertEquals(listOf("carol#0"), emitterOf(2).states().map { it.king }, "another game's subscriber got a push")
    }

    @Test
    fun `lobby codes match regardless of case`() {
        stream.subscribe("ABC", "alice")

        stream.publish("abc")

        assertEquals(2, emitterOf(0).states().size)
    }

    @Test
    fun `an unknown lobby fails the subscription and registers nothing`() {
        assertThrows<ResourceNotFoundException> { stream.subscribe("missing", "alice") }

        assertEquals(0, stream.subscriberCount("missing"))
    }

    @Test
    fun `completion, timeout and error each remove the emitter`() {
        stream.subscribe("abc", "alice")
        stream.subscribe("abc", "bob")
        stream.subscribe("abc", "carol")
        assertEquals(3, stream.subscriberCount("abc"))

        emitterOf(0).completion!!.run()
        assertEquals(2, stream.subscriberCount("abc"))
        emitterOf(1).timeout!!.run()
        assertEquals(1, stream.subscriberCount("abc"))
        emitterOf(2).error!!.accept(RuntimeException("boom"))
        assertEquals(0, stream.subscriberCount("abc"))

        stream.publish("abc")
        stream.heartbeat()
        assertEquals(listOf(1, 1, 1), stream.emitters.map { it.sent.size }, "a removed emitter was written to")
    }

    @Test
    fun `a subscriber whose send fails is dropped and the others still get the push`() {
        stream.subscribe("abc", "alice")
        stream.subscribe("abc", "bob")
        emitterOf(0).broken = true

        stream.publish("abc")

        assertEquals(1, stream.subscriberCount("abc"))
        assertEquals(2, emitterOf(1).states().size)
    }

    @Test
    fun `heartbeat sends a comment to every subscriber and drops dead ones`() {
        stream.subscribe("abc", "alice")
        stream.subscribe("other", "bob")
        emitterOf(1).broken = true

        stream.heartbeat()

        assertEquals(1, emitterOf(0).heartbeats())
        assertEquals(1, emitterOf(0).states().size, "a heartbeat is not a state event")
        assertEquals(0, stream.subscriberCount("other"))
    }

    @Test
    fun `player A's stream never carries B's role knowledge`() {
        val roles = listOf(
            UserRoleMap("alice", ROLE.MERLIN),
            UserRoleMap("bob", ROLE.ASSASSIN),
            UserRoleMap("carol", ROLE.MORGANA),
            UserRoleMap("dave", ROLE.PERCIVAL),
            UserRoleMap("erin", ROLE.MORDRED),
        )
        val lobby = LobbyBuilder("roles")
            .info { playersName = roles.map { it.userName }.toMutableList(); king = "alice"; currentRound = 1 }
            .apply { userRoles = roles.toMutableList() }
            .build()
        val repo = mock(LobbyRepository::class.java)
        `when`(repo.findLobbyByLobbyCode("roles")).thenReturn(lobby)
        val realStream = RecordingGameStateStream(GameInfoStateView(GameService(repo, mock(ApplicationEventPublisher::class.java))))

        realStream.subscribe("roles", "alice")
        realStream.subscribe("roles", "bob")
        realStream.publish("roles")

        val mapper = ObjectMapper()
        realStream.emitters.forEach { emitter ->
            val states: List<Info> = emitter.states()
            assertEquals(2, states.size)
            states.map { mapper.writeValueAsString(it) }.forEach { json ->
                ROLE.values().forEach { role -> assertFalse(json.contains(role.name), "role ${role.name} leaked: $json") }
                assertFalse(json.contains("\"role\"") || json.contains("\"sees\""), "role knowledge leaked: $json")
            }
        }
        assertTrue(realStream.emitters.all { it.states().all { info -> info.playersName.size == 5 } })
    }
}
