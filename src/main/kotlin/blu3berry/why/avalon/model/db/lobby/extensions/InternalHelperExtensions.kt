package blu3berry.why.avalon.model.db.lobby.extensions

import blu3berry.why.avalon.api.errorhandling.exceptions.ConflictException
import blu3berry.why.avalon.model.db.lobby.Lobby
import blu3berry.why.avalon.model.enums.ROLE
import blu3berry.why.avalon.model.enums.SCORE
import blu3berry.why.avalon.model.enums.WINNER
import blu3berry.why.avalon.model.network.RoundVote

internal val Lobby.playerSize: Int
    get() = this.info.playersName.size


internal val Lobby.currentChosen: MutableList<String>
    get() = this.votes[this.info.currentRound].chosen

internal fun Lobby.addNewVoteRound()  =
    this.votes.add(RoundVote(this.info.king!!, mutableListOf(), mutableListOf()))

internal fun Lobby.addNewAdventureVoteRound()  =
    this.adventureVotes.add(RoundVote(this.info.king!!, currentChosen, mutableListOf()))

private fun Lobby.findKingIndex(): Int {
    return this.info.playersName.indexOf(this.info.playersName.first {
        this.info.king == it
    })
}

private fun Lobby.nextKing(): String {
    var idx = findKingIndex() + 1

    if (idx == this.playerSize)
        idx = 0

    this.info.king = this.info.playersName[idx]

    return this.info.king!!
}

internal fun Lobby.nextRound() {
    this.info.currentRound++
    this.info.isAdventure = false
    this.info.selectedForAdventure.clear()

    this.setPlayerSelectNum()
    nextKing()
    addNewVoteRound()
}

internal fun Lobby.startAdventure() {
    this.info.failCounter = 0
    this.info.isAdventure = true
    this.info.currentAdventure++
    this.info.selectedForAdventure = currentChosen
    addNewAdventureVoteRound()
}

internal val Lobby.hasWinner: Boolean
    get() = this.info.winner != WINNER.NOT_DECIDED

internal val Lobby.goodHasThreeSuccesses: Boolean
    get() = this.info.scores.count { it == SCORE.GOOD } >= 3

internal val Lobby.hasAssassin: Boolean
    get() = this.userRoles.any { it.role == ROLE.ASSASSIN }

// Derived on purpose (no stored flag): the mobile client derives the same phase from the same fields.
internal val Lobby.isAssassinPhase: Boolean
    get() = !hasWinner && goodHasThreeSuccesses && !this.info.assassinHasGuessed

internal fun Lobby.checkGameStillOpen() {
    if (hasWinner)
        ConflictException.Throw("The game is over")
    if (isAssassinPhase)
        ConflictException.Throw("The game is in the assassin phase")
}