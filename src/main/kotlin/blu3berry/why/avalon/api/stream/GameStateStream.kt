package blu3berry.why.avalon.api.stream

import blu3berry.why.avalon.dal.events.GameStateChanged
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.http.MediaType
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Registry of game-state SSE subscribers, one [SseEmitter] per connected player.
 *
 * In-memory on purpose: a single avalon-spring pod serves every game, so a subscriber and the
 * action that changes its game always meet in this JVM. Running more than one pod needs a
 * cross-pod broadcast (e.g. Redis pub/sub or a Mongo change stream) in front of [publish].
 *
 * Each subscriber gets its own view from [GameStateView], built for its own username; one
 * player's view is never sent to another.
 */
@Component
class GameStateStream(private val view: GameStateView) {

    private val log = LoggerFactory.getLogger(GameStateStream::class.java)

    private val subscribers = ConcurrentHashMap<String, MutableSet<Subscriber>>()

    class Subscriber(val lobbyCode: String, val username: String, val emitter: SseEmitter)

    /** Opens a stream for [username] on [lobbyCode] and sends the current state as the first event. */
    fun subscribe(lobbyCode: String, username: String): SseEmitter {
        val subscriber = Subscriber(key(lobbyCode), username, newEmitter())
        val emitter = subscriber.emitter
        emitter.onCompletion { unregister(subscriber) }
        emitter.onTimeout {
            unregister(subscriber)
            emitter.complete()
        }
        emitter.onError { unregister(subscriber) }

        // Register before the first read, and read+send under the subscriber's lock: a concurrent
        // action then either lands in the initial snapshot or is pushed after it, never before it.
        subscribers.computeIfAbsent(subscriber.lobbyCode) { ConcurrentHashMap.newKeySet() }.add(subscriber)
        try {
            pushState(subscriber)
        } catch (e: Exception) {
            // e.g. unknown lobby: nothing has been streamed yet, so the normal error response applies.
            unregister(subscriber)
            throw e
        }
        return emitter
    }

    /** Pushes a fresh `state` event to every subscriber of [lobbyCode], each built for its own player. */
    fun publish(lobbyCode: String) {
        subscribers[key(lobbyCode)]?.forEach { subscriber ->
            try {
                pushState(subscriber)
            } catch (e: IOException) {
                // Client went away; the container reports it, we only forget the emitter.
                unregister(subscriber)
            } catch (e: Exception) {
                log.warn("Dropping game-state subscriber {} on {}: {}", subscriber.username, subscriber.lobbyCode, e.toString())
                unregister(subscriber)
                runCatching { subscriber.emitter.completeWithError(e) }
            }
        }
    }

    @EventListener
    fun onGameStateChanged(event: GameStateChanged) = publish(event.lobbyCode)

    /** Keeps idle connections open through proxies; also detects dead clients. */
    @Scheduled(fixedRate = HEARTBEAT_MS, initialDelay = HEARTBEAT_MS)
    fun heartbeat() {
        subscribers.values.flatten().forEach { subscriber ->
            try {
                synchronized(subscriber) { subscriber.emitter.send(SseEmitter.event().comment(HEARTBEAT_COMMENT)) }
            } catch (e: Exception) {
                unregister(subscriber)
            }
        }
    }

    internal fun subscriberCount(lobbyCode: String): Int = subscribers[key(lobbyCode)]?.size ?: 0

    protected open fun newEmitter(): SseEmitter = SseEmitter(EMITTER_TIMEOUT_MS)

    private fun pushState(subscriber: Subscriber) = synchronized(subscriber) {
        val state = view.forPlayer(subscriber.lobbyCode, subscriber.username)
        subscriber.emitter.send(SseEmitter.event().name(STATE_EVENT).data(state, MediaType.APPLICATION_JSON))
    }

    private fun unregister(subscriber: Subscriber) {
        subscribers.computeIfPresent(subscriber.lobbyCode) { _, set ->
            set.remove(subscriber)
            set.ifEmpty { null }
        }
    }

    // Same normalisation as ILobbyOperations.lobbyByCode, so any casing of a code reaches one game.
    private fun key(lobbyCode: String) = lobbyCode.lowercase(Locale.getDefault())

    companion object {
        const val STATE_EVENT = "state"
        const val HEARTBEAT_COMMENT = "heartbeat"
        const val HEARTBEAT_MS = 15_000L
        /** The server closes a stream after 30 min; clients reconnect and re-fetch full state. */
        const val EMITTER_TIMEOUT_MS = 30 * 60 * 1000L
    }
}
