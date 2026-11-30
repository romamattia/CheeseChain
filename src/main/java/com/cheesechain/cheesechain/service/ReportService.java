package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.dto.ReportMensileResponse;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import com.cheesechain.cheesechain.repository.LottoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/**
 * Servizio applicativo per la generazione dei report mensili di produzione e Gas Fees (FR-U5).
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private static final int MIN_ANNO = 2000;
    private static final int MAX_ANNO = 2100;

    private final CaseificioRepository caseificioRepository;
    private final LottoRepository lottoRepository;

    /**
     * Calcola il report mensile per il caseificio autenticato (default: mese e anno correnti).
     */
    @Transactional(readOnly = true)
    public ReportMensileResponse getReportMensile(String email, Integer anno, Integer mese) {
        YearMonth current = YearMonth.now();
        int targetAnno = anno != null ? anno : current.getYear();
        int targetMese = mese != null ? mese : current.getMonthValue();

        if (targetAnno < MIN_ANNO || targetAnno > MAX_ANNO || targetMese < 1 || targetMese > 12) {
            throw new IllegalArgumentException("Parametri anno/mese non validi per il report mensile");
        }

        Caseificio caseificio = findCaseificioByEmail(email);
        YearMonth period = YearMonth.of(targetAnno, targetMese);
        LocalDateTime inizioMese = period.atDay(1).atStartOfDay();
        LocalDateTime fineMese = period.atEndOfMonth().atTime(LocalTime.MAX);

        List<Lotto> lottiMese = lottoRepository.findByCaseificioIdAndCreatedAtBetweenOrderByCreatedAtDescIdDesc(
                caseificio.getId(),
                inizioMese,
                fineMese
        );

        long lottiTotaliMese = lottiMese.size();
        long lottiNotarizzati = 0;
        long lottiPendenti = 0;
        long lottiFalliti = 0;
        BigDecimal quantitaTotaleKg = BigDecimal.ZERO;
        BigInteger totaleGasUsed = BigInteger.ZERO;
        BigDecimal costoTotaleGasEur = BigDecimal.ZERO;

        for (Lotto lotto : lottiMese) {
            switch (lotto.getStato()) {
                case NOTARIZED -> lottiNotarizzati++;
                case PENDING_ONCHAIN -> lottiPendenti++;
                case FAILED -> lottiFalliti++;
            }
            if (lotto.getQuantitaKg() != null) {
                quantitaTotaleKg = quantitaTotaleKg.add(BigDecimal.valueOf(lotto.getQuantitaKg()));
            }
            if (lotto.getGasUsed() != null) {
                totaleGasUsed = totaleGasUsed.add(lotto.getGasUsed());
            }
            if (lotto.getGasCostEur() != null) {
                costoTotaleGasEur = costoTotaleGasEur.add(lotto.getGasCostEur());
            }
        }

        PianoSaaS piano = caseificio.getPianoSaas();
        int limiteLottiMensili = piano.getLimiteLottiMensili();

        BigDecimal percentualeUtilizzoPiano = limiteLottiMensili > 0
                ? BigDecimal.valueOf(lottiTotaliMese)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(limiteLottiMensili), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal costoMedioGasPerLottoEur = lottiNotarizzati > 0
                ? costoTotaleGasEur.divide(BigDecimal.valueOf(lottiNotarizzati), 6, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new ReportMensileResponse(
                targetAnno,
                targetMese,
                piano,
                limiteLottiMensili,
                lottiTotaliMese,
                lottiNotarizzati,
                lottiPendenti,
                lottiFalliti,
                percentualeUtilizzoPiano,
                quantitaTotaleKg.setScale(2, RoundingMode.HALF_UP),
                totaleGasUsed,
                costoTotaleGasEur,
                costoMedioGasPerLottoEur
        );
    }

    private Caseificio findCaseificioByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return caseificioRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Caseificio non trovato"));
    }
}
