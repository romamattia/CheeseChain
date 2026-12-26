package com.cheesechain.cheesechain.support;

import com.cheesechain.cheesechain.service.TotpService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Orologio che i test possono far avanzare: gli OTP valgono una sola volta e un nuovo codice arriva
 * ogni 30 secondi, quindi i test spostano l'ora invece di aspettare davvero.
 */
public class OrologioDiTest extends Clock {

    private Instant adesso = Instant.now();

    public synchronized void avanza(Duration durata) {
        adesso = adesso.plus(durata);
    }

    public synchronized void azzera() {
        adesso = Instant.now();
    }

    /** Passa all'intervallo TOTP successivo e restituisce il codice mostrato dall'app. */
    public synchronized String prossimoCodice(TotpService totpService, String secret) {
        avanza(Duration.ofSeconds(30));
        return totpService.generateCodeAt(secret, adesso);
    }

    @Override
    public synchronized Instant instant() {
        return adesso;
    }

    @Override
    public ZoneId getZone() {
        return ZoneId.systemDefault();
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @TestConfiguration
    public static class Config {
        @Bean
        @Primary
        OrologioDiTest orologioDiTest() {
            return new OrologioDiTest();
        }
    }
}
