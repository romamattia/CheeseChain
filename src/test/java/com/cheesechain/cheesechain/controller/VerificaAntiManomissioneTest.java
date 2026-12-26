package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import com.cheesechain.cheesechain.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Casi di manomissione riprodotti nell'audit: S2, S3, S4, S15, B1 e B2. */
class VerificaAntiManomissioneTest extends IntegrationTestBase {

    private static final String ESTRANEO = "0x2222222222222222222222222222222222222222";

    @Test
    void s2_recordFirmatoDaUnAltroIndirizzoNonEAutentico() throws Exception {
        Sessione sessione = registraELogin("s2@caseificio.it");
        usaReal();
        creaLotto(sessione, "LOTTO-S2").andExpect(status().isCreated());
        verifica("LOTTO-S2").andExpect(jsonPath("$.statoVerifica").value("AUTHENTIC"));

        // Stesso hash corretto, ma il firmatario on-chain non è il wallet del caseificio
        String hash = lottoRepository.findByCodiceLotto("LOTTO-S2").orElseThrow().getDataHashSha256();
        registro.scriviRecord(sessione.wallet(), "LOTTO-S2", hash, ESTRANEO);

        verifica("LOTTO-S2")
                .andExpect(jsonPath("$.autentico").value(false))
                .andExpect(jsonPath("$.statoVerifica").value("TAMPERED"))
                .andExpect(jsonPath("$.produttoreOnChain").value(ESTRANEO));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_ONCHAIN", "FAILED"})
    void s3_cambiareLoStatoNonNascondeLaManomissione(String statoForzato) throws Exception {
        Sessione sessione = registraELogin("s3@caseificio.it");
        creaLotto(sessione, "LOTTO-S3").andExpect(status().isCreated());

        Lotto lotto = lottoRepository.findByCodiceLotto("LOTTO-S3").orElseThrow();
        lotto.setTipoFormaggio("Formaggio contraffatto");
        lotto.setStato(StatoNotarizzazione.valueOf(statoForzato));
        lottoRepository.save(lotto);

        verifica("LOTTO-S3").andExpect(jsonPath("$.statoVerifica").value("TAMPERED"));
    }

    @Test
    void s4_nomeELocalitaDelProduttoreSonoCopertiDallHash() throws Exception {
        Sessione sessione = registraELogin("s4@caseificio.it");
        creaLotto(sessione, "LOTTO-S4A").andExpect(status().isCreated());
        creaLotto(sessione, "LOTTO-S4B").andExpect(status().isCreated());

        Lotto a = lottoRepository.findByCodiceLotto("LOTTO-S4A").orElseThrow();
        a.setProduttoreRagioneSociale("Caseificio Falso");
        lottoRepository.save(a);
        Lotto b = lottoRepository.findByCodiceLotto("LOTTO-S4B").orElseThrow();
        b.setProduttoreLocalita("Altrove");
        lottoRepository.save(b);

        verifica("LOTTO-S4A").andExpect(jsonPath("$.statoVerifica").value("TAMPERED"));
        verifica("LOTTO-S4B").andExpect(jsonPath("$.statoVerifica").value("TAMPERED"));
    }

    @Test
    void s15_lHashSiRicalcolaDallaStringaCanonicaPubblica() throws Exception {
        Sessione sessione = registraELogin("s15@caseificio.it");
        Map<String, Object> corpo = corpoLotto("LOTTO-S15", otp(sessione));
        corpo.put("note", "Affinato in grotta è perché è più buono 🧀");
        postJson("/api/lotti", sessione, corpo).andExpect(status().isCreated());

        JsonNode json = leggi(verifica("LOTTO-S15"));
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(json.get("canonicalString").asText().getBytes(StandardCharsets.UTF_8));
        assertThat(HexFormat.of().formatHex(digest)).isEqualTo(json.get("hashOnChain").asText());
    }

    @Test
    void b1_spostareIlSeparatoreTraICampiCambiaLHash() throws Exception {
        Sessione sessione = registraELogin("b1@caseificio.it");
        // Con il vecchio formato "a|b|c" questi valori producevano la stessa stringa della versione alterata sotto
        Map<String, Object> corpo = corpoLotto("LOTTO-B1", otp(sessione));
        corpo.put("tipoFormaggio", "Mozzarella|2026-11-01|99.00|x");
        corpo.put("note", "y");
        postJson("/api/lotti", sessione, corpo).andExpect(status().isCreated());

        Lotto lotto = lottoRepository.findByCodiceLotto("LOTTO-B1").orElseThrow();
        lotto.setTipoFormaggio("Mozzarella");
        lotto.setDataProduzione(LocalDate.of(2026, 11, 1));
        lotto.setQuantitaKg(new BigDecimal("99.00"));
        lotto.setNote("x|2026-11-30|12.50|y");
        lottoRepository.save(lotto);

        verifica("LOTTO-B1").andExpect(jsonPath("$.statoVerifica").value("TAMPERED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.001", "0", "-1", "\"Infinity\"", "\"NaN\"", "12345678901"})
    void b2_quantitaNonValideRifiutate(String quantita) throws Exception {
        Sessione sessione = registraELogin("b2@caseificio.it");
        Map<String, Object> corpo = corpoLotto("LOTTO-B2", otp(sessione));
        corpo.put("quantitaKg", objectMapper.readTree(quantita));

        postJson("/api/lotti", sessione, corpo).andExpect(status().isBadRequest());
        assertThat(lottoRepository.existsByCodiceLotto("LOTTO-B2")).isFalse();
    }

    @Test
    void b2_dataDiProduzioneFuturaRifiutata() throws Exception {
        Sessione sessione = registraELogin("b2data@caseificio.it");
        Map<String, Object> corpo = corpoLotto("LOTTO-B2D", otp(sessione));
        corpo.put("dataProduzione", LocalDate.now().plusDays(1).toString());

        postJson("/api/lotti", sessione, corpo)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dataProduzione").isNotEmpty());
    }
}
