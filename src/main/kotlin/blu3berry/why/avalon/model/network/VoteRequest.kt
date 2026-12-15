package blu3berry.why.avalon.model.network

/**
 * Body of `/vote` and `/adventureVote`. The voter comes from the identity header.
 * [username] is still accepted because the mobile client sends it, but it is ignored.
 */
data class VoteRequest(
    val uservote: Boolean,
    val username: String? = null,
)
