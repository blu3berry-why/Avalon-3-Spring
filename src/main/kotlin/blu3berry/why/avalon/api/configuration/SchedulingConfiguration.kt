package blu3berry.why.avalon.api.configuration

import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling

/** Enables @Scheduled; used by the game-state SSE heartbeat. */
@Configuration
@EnableScheduling
class SchedulingConfiguration
