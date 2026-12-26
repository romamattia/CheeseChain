package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.UpdateAnagraficaRequest;
import com.cheesechain.cheesechain.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Modifica dei dati anagrafici del caseificio (D1, FR-U4). */
class AnagraficaIntegrationTest extends IntegrationTestBase {

    @Test
    void d1_cambiareRagioneSocialeNonInvalidaILottiGiaNotarizzati() throws Exception {
        Sessione sessione = registraELogin("d1@caseificio.it");
        creaLotto(sessione, "LOTTO-D1-PRIMA").andExpect(status().isCreated());

        esegui(put("/api/caseificio/me"), sessione,
                new UpdateAnagraficaRequest("  Nuova Ragione Srl ", "Lecce", "IT99988877766"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ragioneSociale").value("Nuova Ragione Srl"))
                .andExpect(jsonPath("$.localita").value("Lecce"))
                .andExpect(jsonPath("$.partitaIva").value("IT99988877766"));

        // Il lotto già notarizzato resta autentico e mostra i dati certificati allora
        verifica("LOTTO-D1-PRIMA")
                .andExpect(jsonPath("$.statoVerifica").value("AUTHENTIC"))
                .andExpect(jsonPath("$.ragioneSociale").value("Caseificio Test"))
                .andExpect(jsonPath("$.localita").value("Bari"));

        // I lotti successivi usano i dati nuovi
        creaLotto(sessione, "LOTTO-D1-DOPO").andExpect(status().isCreated());
        verifica("LOTTO-D1-DOPO")
                .andExpect(jsonPath("$.statoVerifica").value("AUTHENTIC"))
                .andExpect(jsonPath("$.ragioneSociale").value("Nuova Ragione Srl"));

        assertThat(auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(sessione.id()))
                .anyMatch(log -> log.getAzione().equals("ANAGRAFICA_UPDATED"));
    }

    @Test
    void d1_datiNonValidiPartitaIvaDuplicataEAccessoAnonimo() throws Exception {
        Sessione uno = registraELogin("uno@caseificio.it");
        Sessione due = registraELogin("due@caseificio.it");
        UpdateAnagraficaRequest conPartitaIva = new UpdateAnagraficaRequest("Caseificio", null, "IT11122233344");

        esegui(put("/api/caseificio/me"), uno, conPartitaIva).andExpect(status().isOk());
        esegui(put("/api/caseificio/me"), uno, conPartitaIva).andExpect(status().isOk());
        esegui(put("/api/caseificio/me"), due, conPartitaIva).andExpect(status().isConflict());

        esegui(put("/api/caseificio/me"), uno, new UpdateAnagraficaRequest(" ", null, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.ragioneSociale").isNotEmpty());
        esegui(put("/api/caseificio/me"), null, conPartitaIva).andExpect(status().isUnauthorized());
    }
}
