package blu3berry.why.avalon.tests.stream

import blu3berry.why.avalon.api.stream.GameStateStream
import blu3berry.why.avalon.dal.events.GameStateChanged
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.SpyBean
import org.springframework.context.ApplicationEventPublisher

/** In the real context, a GameStateChanged event published by a service reaches the stream. */
@SpringBootTest
class GameStateStreamWiringTest {

    @SpyBean
    lateinit var stream: GameStateStream

    @Autowired
    lateinit var events: ApplicationEventPublisher

    @Test
    fun `GameStateChanged reaches the stream`() {
        events.publishEvent(GameStateChanged("abc"))

        verify(stream).publish("abc")
    }
}
