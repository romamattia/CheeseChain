package com.cheesechain.cheesechain.repository;

import com.cheesechain.cheesechain.model.AuditLog;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class RepositoryPersistenceTest {

    @Autowired
    private CaseificioRepository caseificioRepository;

    @Autowired
    private LottoRepository lottoRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Test
    void salvaERecuperaCaseificioLottoEAuditLog() {
        Caseificio caseificio = Caseificio.builder()
                .ragioneSociale("Caseificio San Nicola")
                .email("info@caseificiosannicola.it")
                .passwordHash("$2a$10$dummyhash")
                .partitaIva("IT01234567890")
                .localita("Gioia del Colle (BA)")
                .totpEnabled(false)
                .walletAddress("0x1111111111111111111111111111111111111111")
                .build();

        Caseificio savedCaseificio = caseificioRepository.save(caseificio);
        assertThat(savedCaseificio.getId()).isNotNull();
        assertThat(savedCaseificio.getPianoSaas()).isEqualTo(PianoSaaS.BASE);
        assertThat(savedCaseificio.getCreatedAt()).isNotNull();
        assertThat(caseificioRepository.existsByEmail("info@caseificiosannicola.it")).isTrue();
        assertThat(caseificioRepository.findByEmail("info@caseificiosannicola.it")).isPresent();

        Lotto lotto = Lotto.builder()
                .codiceLotto("LOTTO-2026-001")
                .tipoFormaggio("Mozzarella di Gioia del Colle DOP")
                .dataProduzione(LocalDate.of(2026, 11, 30))
                .quantitaKg(new BigDecimal("45.50"))
                .produttoreRagioneSociale("Caseificio San Nicola")
                .note("Latte crudo locale")
                .dataHashSha256("a".repeat(64))
                .gasUsed(BigInteger.valueOf(65000L))
                .gasCostEur(new BigDecimal("0.002500"))
                .caseificio(savedCaseificio)
                .build();

        Lotto savedLotto = lottoRepository.save(lotto);
        assertThat(savedLotto.getId()).isNotNull();
        assertThat(savedLotto.getStato()).isEqualTo(StatoNotarizzazione.PENDING_ONCHAIN);
        assertThat(savedLotto.getCreatedAt()).isNotNull();
        assertThat(lottoRepository.existsByCodiceLotto("LOTTO-2026-001")).isTrue();
        assertThat(lottoRepository.findByCodiceLotto("LOTTO-2026-001")).isPresent();
        assertThat(lottoRepository.findByCaseificioIdOrderByCreatedAtDesc(savedCaseificio.getId())).hasSize(1);
        assertThat(lottoRepository.countByCaseificioIdAndCreatedAtBetween(
                savedCaseificio.getId(),
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now().plusDays(1)
        )).isEqualTo(1L);

        AuditLog audit = AuditLog.builder()
                .caseificioId(savedCaseificio.getId())
                .codiceLotto("LOTTO-2026-001")
                .azione("NOTARIZE_AUTHORIZED")
                .esito("SUCCESS")
                .walletAddress(savedCaseificio.getWalletAddress())
                .build();

        AuditLog savedAudit = auditLogRepository.save(audit);
        assertThat(savedAudit.getId()).isNotNull();
        assertThat(savedAudit.getTimestamp()).isNotNull();

        List<AuditLog> logs = auditLogRepository.findByCaseificioIdOrderByTimestampDesc(savedCaseificio.getId());
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getAzione()).isEqualTo("NOTARIZE_AUTHORIZED");
    }
}
