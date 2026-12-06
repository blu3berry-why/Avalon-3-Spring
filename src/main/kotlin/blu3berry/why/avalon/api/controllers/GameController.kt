package blu3berry.why.avalon.api.controllers

import blu3berry.why.avalon.dal.interfaces.IGameService
import blu3berry.why.avalon.model.network.*
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("game")
class GameController(val gameService: IGameService) {
    @GetMapping("/{lobbyCode}")
    fun getGameInfo(@PathVariable lobbyCode: String): Info =
        gameService.getGameInfo(lobbyCode)


    //TODO változtattamm erról: @RequestBody username: String check if good still
    @GetMapping("/{lobbyCode}/character")
    fun getCharacter(@PathVariable lobbyCode: String, @RequestHeader("Avalon-Header-Logged-In-User-Username") username: String): CharacterInfo =
        gameService.getCharacter(lobbyCode, username)

    @PostMapping("/{lobbyCode}/select")
    fun selectForAdventure(@PathVariable lobbyCode: String, @RequestBody selected: List<String>,@RequestHeader("Avalon-Header-Logged-In-User-Username") username: String): Message =
        gameService.select(lobbyCode, selected, username)


    // The voter is the caller from the identity header; a username in the body is ignored.
    @PostMapping("/{lobbyCode}/vote")
    fun vote(@PathVariable lobbyCode: String, @RequestBody vote: VoteRequest, @RequestHeader("Avalon-Header-Logged-In-User-Username") username: String): Message =
        gameService.vote(lobbyCode, SingleVote(username, vote.uservote))

    @PostMapping("/{lobbyCode}/adventureVote")
    fun adventure(@PathVariable lobbyCode: String, @RequestBody vote: VoteRequest, @RequestHeader("Avalon-Header-Logged-In-User-Username") username: String): Message =
        gameService.adventureVote(lobbyCode, SingleVote(username, vote.uservote))


    @PostMapping("/{lobbyCode}/assassin")
    fun assassin(@PathVariable lobbyCode: String, @RequestBody guess: AssassinGuess, @RequestHeader("Avalon-Header-Logged-In-User-Username") username: String): Message =
        gameService.guess(lobbyCode, guess, username)


}