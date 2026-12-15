package blu3berry.why.avalon.tests.stream

import blu3berry.why.avalon.api.controllers.GameStreamController
import blu3berry.why.avalon.api.controllers.LobbyController
import blu3berry.why.avalon.api.errorhandling.handler.ExceptionHandlerController
import blu3berry.why.avalon.api.stream.GameInfoStateView
import blu3berry.why.avalon.api.stream.GameStateStream
import blu3berry.why.avalon.dal.events.GameStateChanged
import blu3berry.why.avalon.dal.repository.LobbyRepository
import blu3berry.why.avalon.dal.services.GameService
import blu3berry.why.avalon.dal.services.LobbyService
import blu3berry.why.avalon.dal.services.RandomizeService
import blu3berry.why.avalon.mockdata.builders.LobbyBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.context.ApplicationEventPublisher
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders

/** End to end through real SseEmitters: HTTP action -> service -> event -> stream -> each subscriber's response. */
class GameStreamControllerTest {

    private val header = "Avalon-Header-Logged-In-User-Username"
    private lateinit var stream: GameStateStream
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        val repo = mock(LobbyRepository::class.java)
        `when`(repo.findLobbyByLobbyCode("abc"))
            .thenReturn(LobbyBuilder("abc").info { started = false; playersName = mutableListOf("alice", "bob") }.build())
        val events = ApplicationEventPublisher { if (it is GameStateChanged) stream.onGameStateChanged(it) }
        stream = GameStateStream(GameInfoStateView(GameService(repo, events)))
        mvc = MockMvcBuilders
            .standaloneSetup(GameStreamController(stream), LobbyController(LobbyService(RandomizeService(), repo, events)))
            .setControllerAdvice(ExceptionHandlerController())
            .build()
    }

    private fun connect(user: String): MockHttpServletResponse =
        mvc.perform(get("/game/abc/stream").header(header, user).accept(MediaType.TEXT_EVENT_STREAM))
            .andExpect(request().asyncStarted())
            .andReturn().response

    private fun MockHttpServletResponse.stateEvents(): List<String> =
        contentAsString.split("\n\n").filter { it.startsWith("event:state\n") }

    @Test
    fun `connecting streams the current state first, as the GET body`() {
        val response = connect("alice")

        assertTrue(response.contentType!!.startsWith(MediaType.TEXT_EVENT_STREAM_VALUE), response.contentType)
        assertTrue(response.contentAsString.startsWith("event:state\ndata:{"), response.contentAsString)
        val events = response.stateEvents()
        assertEquals(1, events.size)
        assertTrue(events[0].contains("\"playersName\":[\"alice\",\"bob\"]"), events[0])
        // docs/game-state-sse.md documents these wire names.
        assertTrue(events[0].contains("\"isAdventure\":false"), events[0])
    }

    @Test
    fun `an action pushes a new state event to each subscriber`() {
        val alice = connect("alice")
        val bob = connect("bob")

        mvc.perform(post("/lobby/abc/join").header(header, "carol")).andExpect(status().isOk)

        listOf(alice, bob).forEach { response ->
            val events = response.stateEvents()
            assertEquals(2, events.size, response.contentAsString)
            assertTrue(events[1].contains("\"playersName\":[\"alice\",\"bob\",\"carol\"]"), events[1])
        }
    }

    @Test
    fun `the stream requires the identity header`() {
        mvc.perform(get("/game/abc/stream").accept(MediaType.TEXT_EVENT_STREAM))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `an unknown lobby is a 404, not an open stream`() {
        mvc.perform(get("/game/nope/stream").header(header, "alice").accept(MediaType.TEXT_EVENT_STREAM))
            .andExpect(request().asyncNotStarted())
            .andExpect(status().isNotFound)
    }
}
