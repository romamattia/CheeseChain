package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HashServiceTest {

    private final HashService hashService = new HashService();

    private Lotto buildSampleLotto(double quantitaKg, String note, String tipoFormaggio) {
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
                .quantitaKg(BigDecimal.valueOf(quantitaKg))
                .note(note)
                .produttoreRagioneSociale("Caseificio Test")
                .produttoreLocalita("Bari")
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
                .isEqualTo("CHEESECHAIN-v2|14:LOTTO-2026-001|16:Burrata Pugliese|10:2026-11-30|5:45.50|0:|15:Caseificio Test|4:Bari|1:7");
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

            assertThat(canonicalItaly).isEqualTo("CHEESECHAIN-v2|14:LOTTO-2026-001|14:Mozzarella DOP|10:2026-11-30|5:12.50|11:Latte crudo|15:Caseificio Test|4:Bari|1:7");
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

    @Test
    void separatoreDentroUnCampoNonCreaCollisioni() {
        Lotto a = buildSampleLotto(10, "b|c", "a");
        Lotto b = buildSampleLotto(10, "c", "a|b");

        assertThat(hashService.calcolaHashLotto(a)).isNotEqualTo(hashService.calcolaHashLotto(b));
    }

    @Test
    void quantitaConPiuDiDueDecimaliNonVieneArrotondataInSilenzio() {
        Lotto lotto = buildSampleLotto(10.001, null, "Burrata");

        assertThatThrownBy(() -> hashService.calcolaHashLotto(lotto)).isInstanceOf(ArithmeticException.class);
    }
}
