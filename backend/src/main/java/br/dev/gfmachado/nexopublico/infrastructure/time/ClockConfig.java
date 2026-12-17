package br.dev.gfmachado.nexopublico.infrastructure.time;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * The application's single clock. Classes that decide by the current time receive it instead of calling
 * {@code now()}, so tests can fix or move the time; the Chamber's date comes from core/rule/ChamberCalendar.
 */
@Configuration
public class ClockConfig {

    /** System clock in the server's default zone: the time the {@code now()} calls read. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
