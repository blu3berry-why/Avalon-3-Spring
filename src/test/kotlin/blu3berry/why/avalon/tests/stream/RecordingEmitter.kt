package blu3berry.why.avalon.tests.stream

import blu3berry.why.avalon.api.stream.GameStateStream
import blu3berry.why.avalon.api.stream.GameStateView
import blu3berry.why.avalon.model.network.Info
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.io.IOException
import java.util.function.Consumer

/** An [SseEmitter] that records what is sent and keeps its lifecycle callbacks so tests can fire them. */
class RecordingEmitter : SseEmitter(0L) {
    val sent = mutableListOf<List<Any>>()
    var broken = false
    var completion: Runnable? = null
    var timeout: Runnable? = null
    var error: Consumer<Throwable>? = null

    override fun send(builder: SseEventBuilder) {
        if (broken) throw IOException("client went away")
        sent += builder.build().map { it.data }
    }

    override fun onCompletion(callback: Runnable) {
        completion = callback
        super.onCompletion(callback)
    }

    override fun onTimeout(callback: Runnable) {
        timeout = callback
        super.onTimeout(callback)
    }

    override fun onError(callback: Consumer<Throwable>) {
        error = callback
        super.onError(callback)
    }

    /** Payloads of the `state` events, in order. */
    fun states(): List<Info> = sent
        .filter { parts -> parts.any { it is String && it.contains("event:${GameStateStream.STATE_EVENT}\n") } }
        .map { parts -> parts.single { it is Info } as Info }

    fun heartbeats(): Int = sent.count { parts -> parts.any { it is String && it.startsWith(":${GameStateStream.HEARTBEAT_COMMENT}") } }
}

/** A [GameStateStream] whose emitters are [RecordingEmitter]s, remembered in creation order. */
class RecordingGameStateStream(view: GameStateView) : GameStateStream(view) {
    val emitters = mutableListOf<RecordingEmitter>()
    override fun newEmitter(): SseEmitter = RecordingEmitter().also { emitters += it }
}
