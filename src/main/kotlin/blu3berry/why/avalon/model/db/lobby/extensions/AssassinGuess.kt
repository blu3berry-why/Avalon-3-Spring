package blu3berry.why.avalon.model.db.lobby.extensions

import blu3berry.why.avalon.api.errorhandling.exceptions.ConflictException
import blu3berry.why.avalon.model.db.lobby.Lobby
import blu3berry.why.avalon.model.enums.ROLE
import blu3berry.why.avalon.model.enums.WINNER

internal fun Lobby.assassinGuess_impl(guessedUsername: String, username: String) {
    if (!isAssassinPhase)
        ConflictException.Throw("The game is not in the assassin phase")

    if (userRoles.none { it.userName == username && it.role == ROLE.ASSASSIN })
        ConflictException.Throw("You are not the assassin")

    val guessedRole = userRoles.firstOrNull { it.userName == guessedUsername }?.role
        ?: ConflictException.Throw("No player named $guessedUsername in this game")

    info.assassinHasGuessed = true
    info.winner = if (guessedRole.isMerlin) WINNER.EVIL else WINNER.GOOD
}
