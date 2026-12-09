package br.com.impactar.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @EnableScheduling: job da fila de e-mails (EmailOutboxProcessor).
 * Clock: hora atual injetável — testes controlam a expiração dos links.
 */
@Configuration
@EnableScheduling
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
