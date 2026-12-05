package blu3berry.why.avalon.tests.controllers

import blu3berry.why.avalon.api.controllers.GameController
import blu3berry.why.avalon.api.errorhandling.handler.ExceptionHandlerController
import blu3berry.why.avalon.dal.interfaces.IGameService
import blu3berry.why.avalon.model.network.AssassinGuess
import blu3berry.why.avalon.model.network.Message
import blu3berry.why.avalon.model.network.SingleVote
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders

class GameControllerIdentityTest {

    private val header = "Avalon-Header-Logged-In-User-Username"
    private lateinit var gameService: IGameService
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        gameService = mock(IGameService::class.java)
        `when`(gameService.vote("abc", SingleVote("alice", true))).thenReturn(Message.OK)
        `when`(gameService.adventureVote("abc", SingleVote("alice", false))).thenReturn(Message.OK)
        `when`(gameService.guess("abc", AssassinGuess("bob"), "alice")).thenReturn(Message.OK)
        mvc = MockMvcBuilders.standaloneSetup(GameController(gameService))
            .setControllerAdvice(ExceptionHandlerController())
            .build()
    }

    private fun postJson(path: String, body: String, user: String?) =
        post(path).contentType(MediaType.APPLICATION_JSON).content(body)
            .apply { if (user != null) header(header, user) }

    @Test
    fun `team vote is cast as the header user, not the body user`() {
        mvc.perform(postJson("/game/abc/vote", """{"username":"bob","uservote":true}""", "alice"))
            .andExpect(status().isOk)

        verify(gameService).vote("abc", SingleVote("alice", true))
    }

    @Test
    fun `team vote body without a username is accepted`() {
        mvc.perform(postJson("/game/abc/vote", """{"uservote":true}""", "alice"))
            .andExpect(status().isOk)

        verify(gameService).vote("abc", SingleVote("alice", true))
    }

    @Test
    fun `quest vote is cast as the header user, not the body user`() {
        mvc.perform(postJson("/game/abc/adventureVote", """{"username":"bob","uservote":false}""", "alice"))
            .andExpect(status().isOk)

        verify(gameService).adventureVote("abc", SingleVote("alice", false))
    }

    @Test
    fun `assassin guess is made as the header user`() {
        mvc.perform(postJson("/game/abc/assassin", """{"guess":"bob"}""", "alice"))
            .andExpect(status().isOk)

        verify(gameService).guess("abc", AssassinGuess("bob"), "alice")
    }

    @Test
    fun `game actions without the identity header are rejected and reach no game logic`() {
        mvc.perform(postJson("/game/abc/vote", """{"username":"bob","uservote":true}""", null))
            .andExpect(status().is4xxClientError)
        mvc.perform(postJson("/game/abc/adventureVote", """{"username":"bob","uservote":true}""", null))
            .andExpect(status().is4xxClientError)
        mvc.perform(postJson("/game/abc/assassin", """{"guess":"bob"}""", null))
            .andExpect(status().is4xxClientError)

        verifyNoInteractions(gameService)
    }
}
