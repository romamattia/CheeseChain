package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import com.cheesechain.cheesechain.service.DueFattoriService;
import com.cheesechain.cheesechain.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Quota mensile sotto richieste contemporanee (B6). La 2FA è sostituita da una versione che accetta sempre:
 * con gli OTP monouso non si potrebbero autorizzare otto richieste nello stesso istante.
 */
class QuotaConcorrenteTest extends IntegrationTestBase {

    @TestConfiguration
    static class SenzaDueFattoriConfig {
        @Bean
        @Primary
        DueFattoriService dueFattoriSempreValida() {
            return new DueFattoriService(null, null, null, null, null, null) {
                @Override
                public void verificaCodice(Long caseificioId, String codice, String azioneSeErrato, String codiceLotto) {
                    // Accetta sempre: qui si prova solo la quota
                }
            };
        }
    }

    @Test
    void b6_conUnSoloPostoLiberoPassaUnaSolaRichiesta() throws Exception {
        Sessione sessione = registraELogin("quota@caseificio.it");
        Caseificio caseificio = caseificioRepository.findById(sessione.id()).orElseThrow();
        for (int i = 0; i < 99; i++) {
            lottoRepository.save(Lotto.builder()
                    .codiceLotto("SEED-" + i)
                    .tipoFormaggio("Scamorza")
                    .dataProduzione(LocalDate.now())
                    .quantitaKg(BigDecimal.TEN)
                    .produttoreRagioneSociale("Caseificio Test")
                    .dataHashSha256("a".repeat(64))
                    .stato(StatoNotarizzazione.NOTARIZED)
                    .caseificio(caseificio)
                    .build());
        }

        List<Callable<Integer>> richieste = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String codice = "LOTTO-GARA-" + i;
            richieste.add(() -> postJson("/api/lotti", sessione, corpoLotto(codice, "123456"))
                    .andReturn().getResponse().getStatus());
        }

        List<Integer> stati = eseguiInsieme(richieste);
        assertThat(stati).containsOnlyOnce(201);
        assertThat(stati).filteredOn(stato -> stato == 403).hasSize(7);
        assertThat(lottoRepository.findByCaseificioIdOrderByCreatedAtDesc(sessione.id())).hasSize(100);
    }
}
