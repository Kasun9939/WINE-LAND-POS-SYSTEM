package nz.kiwitill.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** One clock for the whole app, in the store's time zone (so "today" means NZ today). */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(StoreSettings settings) {
        return Clock.system(ZoneId.of(settings.timeZone()));
    }
}
