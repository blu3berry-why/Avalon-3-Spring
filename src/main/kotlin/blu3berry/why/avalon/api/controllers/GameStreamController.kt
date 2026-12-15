package blu3berry.why.avalon.api.controllers

import blu3berry.why.avalon.api.errorhandling.exceptions.ResourceNotFoundException
import blu3berry.why.avalon.api.stream.GameStateStream
import blu3berry.why.avalon.model.network.Info
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

/** Server-sent stream of `GET /game/{lobbyCode}`. Actions stay plain HTTP. See docs/game-state-sse.md. */
@RestController
@RequestMapping("game")
class GameStreamController(val gameStateStream: GameStateStream) {

    @Operation(
        summary = "Stream the game state",
        description = "Server-sent events. Event `state` carries the same body as GET /game/{lobbyCode}: " +
            "once on connect, then after every state-changing action. A `:heartbeat` comment every 15 s. " +
            "On reconnect, treat the first `state` event as the full state.",
    )
    @ApiResponse(
        responseCode = "200",
        content = [Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = Schema(implementation = Info::class))],
    )
    @ApiResponse(responseCode = "404", description = "Unknown lobby (empty body)")
    @GetMapping("/{lobbyCode}/stream", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun streamGameInfo(
        @PathVariable lobbyCode: String,
        @RequestHeader("Avalon-Header-Logged-In-User-Username") username: String,
    ): ResponseEntity<SseEmitter> =
        try {
            ResponseEntity.ok(gameStateStream.subscribe(lobbyCode, username))
        } catch (e: ResourceNotFoundException) {
            // Handled here, not by ExceptionHandlerController: its JSON Message body cannot be
            // written to a text/event-stream request, which would turn the 404 into a 500.
            ResponseEntity.status(HttpStatus.NOT_FOUND).build()
        }
}
