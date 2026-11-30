package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class HashServiceTest {

    private final HashService hashService = new HashService();

    private Lotto buildSampleLotto(Double quantitaKg, String note, String tipoFormaggio) {
        Caseificio caseificio = Caseificio.builder()
                .id(7L)
                .ragioneSociale("Caseificio Test")
                .email("test@caseificio.it")
                .passwordHash("hash")
                .build();

        return Lotto.builder()
                .codiceLotto("LOTTO-2026-001")
                .tipoFormaggio(tipoFormaggio)
                .dataProduzione(LocalDate.of(2026, 11, 30))
                .quantitaKg(quantitaKg)
                .note(note)
                .caseificio(caseificio)
                .build();
    }

    @Test
    void calcolaHashDeterministicoETrattaNoteNullComeStringaVuota() {
        Lotto lottoConNoteNull = buildSampleLotto(45.5, null, "Burrata Pugliese");
        Lotto lottoConNoteVuote = buildSampleLotto(45.5, "", "Burrata Pugliese");

        String hash1 = hashService.calcolaHashLotto(lottoConNoteNull);
        String hash2 = hashService.calcolaHashLotto(lottoConNoteNull);
        String hashNoteVuote = hashService.calcolaHashLotto(lottoConNoteVuote);

        assertThat(hash1)
                .hasSize(64)
                .matches("[0-9a-f]{64}")
                .isEqualTo(hash2)
                .isEqualTo(hashNoteVuote);

        assertThat(hashService.costruisciStringaCanonica(lottoConNoteNull))
                .isEqualTo("LOTTO-2026-001|Burrata Pugliese|2026-11-30|45.50||7");
    }

    @Test
    void formattaQuantitaSempreConPuntoDecimaleAncheConLocaleItaliano() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ITALY);
            Lotto lottoItaly = buildSampleLotto(12.5, "Latte crudo", "Mozzarella DOP");
            String canonicalItaly = hashService.costruisciStringaCanonica(lottoItaly);
            String hashItaly = hashService.calcolaHashLotto(lottoItaly);

            Locale.setDefault(Locale.US);
            Lotto lottoUs = buildSampleLotto(12.5, "Latte crudo", "Mozzarella DOP");
            String canonicalUs = hashService.costruisciStringaCanonica(lottoUs);
            String hashUs = hashService.calcolaHashLotto(lottoUs);

            assertThat(canonicalItaly).isEqualTo("LOTTO-2026-001|Mozzarella DOP|2026-11-30|12.50|Latte crudo|7");
            assertThat(canonicalItaly).isEqualTo(canonicalUs);
            assertThat(hashItaly).isEqualTo(hashUs);
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void modificaDiUnSoloCarattereProduceHashCompletamenteDiverso() {
        Lotto originale = buildSampleLotto(100.0, "Stagionatura 24 mesi", "Parmigiano Reggiano");
        Lotto modificato = buildSampleLotto(100.0, "Stagionatura 24 mesi", "Parmigiano Reggiani");

        String hashOriginale = hashService.calcolaHashLotto(originale);
        String hashModificato = hashService.calcolaHashLotto(modificato);

        assertThat(hashOriginale).isNotEqualTo(hashModificato);
        assertThat(hashModificato).hasSize(64).matches("[0-9a-f]{64}");
    }
}
