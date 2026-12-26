package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.CreateLottoRequest;
import com.cheesechain.cheesechain.dto.LoginRequest;
import com.cheesechain.cheesechain.dto.RegisterRequest;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import com.cheesechain.cheesechain.repository.AuditLogRepository;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import com.cheesechain.cheesechain.repository.LottoRepository;
import com.cheesechain.cheesechain.service.BlockchainService;
import com.cheesechain.cheesechain.service.TotpService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.cheesechain.cheesechain.support.OrologioDiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(OrologioDiTest.Config.class)
class ReportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CaseificioRepository caseificioRepository;

    @Autowired
    private LottoRepository lottoRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private TotpService totpService;

    @Autowired
    private OrologioDiTest orologio;

    @Autowired
    private BlockchainService blockchainService;

    @BeforeEach
    void setUp() {
        blockchainService.clearMockRegistry();
        auditLogRepository.deleteAll();
        lottoRepository.deleteAll();
        caseificioRepository.deleteAll();
    }

    @Test
    void reportMensileCalcolaKpiGasFeesEIsolamentoMultiTenant() throws Exception {
        AuthSession tenant1 = registerAndLogin("Caseificio Report Uno", "report1@caseificio.it");
        AuthSession tenant2 = registerAndLogin("Caseificio Report Due", "report2@caseificio.it");

        // 2 lotti notarizzati per tenant1 (mock: 90000 gas e 0.003 EUR ciascuno)
        notarizzaLotto(tenant1, "LOTTO-REP-01", "Burrata", 20.5);
        notarizzaLotto(tenant1, "LOTTO-REP-02", "Mozzarella", 14.5);

        // 1 lotto PENDING_ONCHAIN e 1 lotto FAILED per tenant1 nel mese corrente
        Caseificio c1 = caseificioRepository.findById(tenant1.caseificioId()).orElseThrow();
        lottoRepository.save(Lotto.builder()
                .codiceLotto("LOTTO-REP-PEND")
                .tipoFormaggio("Ricotta")
                .dataProduzione(LocalDate.now())
                .quantitaKg(new BigDecimal("5.0"))
                .produttoreRagioneSociale("Caseificio Report Uno")
                .dataHashSha256("c".repeat(64))
                .stato(StatoNotarizzazione.PENDING_ONCHAIN)
                .caseificio(c1)
                .build());
        lottoRepository.save(Lotto.builder()
                .codiceLotto("LOTTO-REP-FAIL")
                .tipoFormaggio("Scamorza")
                .dataProduzione(LocalDate.now())
                .quantitaKg(new BigDecimal("10.0"))
                .produttoreRagioneSociale("Caseificio Report Uno")
                .dataHashSha256("d".repeat(64))
                .stato(StatoNotarizzazione.FAILED)
                .caseificio(c1)
                .build());

        // 1 lotto per tenant2 che NON deve contaminare il report di tenant1
        notarizzaLotto(tenant2, "LOTTO-REP-T2", "Caciocavallo", 100.0);

        YearMonth current = YearMonth.now();

        MvcResult result = mockMvc.perform(get("/api/report/mensile")
                        .header("Authorization", "Bearer " + tenant1.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anno").value(current.getYear()))
                .andExpect(jsonPath("$.mese").value(current.getMonthValue()))
                .andExpect(jsonPath("$.pianoSaas").value("BASE"))
                .andExpect(jsonPath("$.limiteLottiMensili").value(100))
                .andExpect(jsonPath("$.lottiTotaliMese").value(4))
                .andExpect(jsonPath("$.lottiNotarizzati").value(2))
                .andExpect(jsonPath("$.lottiPendenti").value(1))
                .andExpect(jsonPath("$.lottiFalliti").value(1))
                .andExpect(jsonPath("$.percentualeUtilizzoPiano").value(4.0))
                .andExpect(jsonPath("$.quantitaTotaleKg").value(50.0))
                .andExpect(jsonPath("$.totaleGasUsed").value(180000))
                .andExpect(jsonPath("$.costoTotaleGasEur").value(0.006))
                .andExpect(jsonPath("$.costoMedioGasPerLottoEur").value(0.003))
                .andReturn();

        JsonNode reportJson = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(new BigDecimal(reportJson.get("costoTotaleGasEur").asText()))
                .isEqualByComparingTo("0.006");
        assertThat(new BigDecimal(reportJson.get("costoMedioGasPerLottoEur").asText()))
                .isEqualByComparingTo("0.003");
        assertThat(new BigInteger(reportJson.get("totaleGasUsed").asText()))
                .isEqualTo(BigInteger.valueOf(180000));

        // Isolamento multi-tenant: tenant2 vede solo il suo lotto
        mockMvc.perform(get("/api/report/mensile")
                        .param("anno", String.valueOf(current.getYear()))
                        .param("mese", String.valueOf(current.getMonthValue()))
                        .header("Authorization", "Bearer " + tenant2.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lottiTotaliMese").value(1))
                .andExpect(jsonPath("$.lottiNotarizzati").value(1))
                .andExpect(jsonPath("$.lottiPendenti").value(0))
                .andExpect(jsonPath("$.quantitaTotaleKg").value(100.0))
                .andExpect(jsonPath("$.costoTotaleGasEur").value(0.003));

        // Un mese senza lotti restituisce zeri senza errori
        mockMvc.perform(get("/api/report/mensile")
                        .param("anno", "2020")
                        .param("mese", "1")
                        .header("Authorization", "Bearer " + tenant1.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lottiTotaliMese").value(0))
                .andExpect(jsonPath("$.costoTotaleGasEur").value(0))
                .andExpect(jsonPath("$.costoMedioGasPerLottoEur").value(0));

        // Blocco 401 senza JWT
        mockMvc.perform(get("/api/report/mensile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void registrazioneRestituisceTotpQrBase64ValidoDecodificabile() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                "Caseificio QR 2FA",
                "qr2fa@caseificio.it",
                "PasswordSicura2026!",
                "IT11223344556",
                "Putignano (BA)"
        );

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totpQrBase64").value(startsWith("data:image/png;base64,")))
                .andReturn();

        JsonNode json = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String totpUri = json.get("totpUri").asText();
        String dataUri = json.get("totpQrBase64").asText();
        String base64 = dataUri.substring("data:image/png;base64,".length());
        byte[] pngBytes = Base64.getDecoder().decode(base64);

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        assertThat(image).isNotNull();
        LuminanceSource source = new BufferedImageLuminanceSource(image);
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
        Result decoded = new QRCodeReader().decode(bitmap);

        assertThat(decoded.getText()).isEqualTo(totpUri);
    }

    @Test
    void pagineStaticheIndexLoginDashboardAccessibili200Ok() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("Single-Step Notarization")))
                .andExpect(content().string(containsString("login.html")))
                .andExpect(content().string(containsString("verifica.html")));

        mockMvc.perform(get("/login.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("/api/auth/register")))
                .andExpect(content().string(containsString("/api/auth/login")));

        mockMvc.perform(get("/dashboard.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("/api/lotti")))
                .andExpect(content().string(containsString("/api/report/mensile")))
                .andExpect(content().string(containsString("/api/audit")));
    }

    private void notarizzaLotto(AuthSession session,
                                String codiceLotto,
                                String tipoFormaggio,
                                double quantitaKg) throws Exception {
        String totpCode = orologio.prossimoCodice(totpService, session.totpSecret());
        CreateLottoRequest req = new CreateLottoRequest(
                codiceLotto,
                tipoFormaggio,
                LocalDate.now(),
                BigDecimal.valueOf(quantitaKg),
                null,
                totpCode
        );

        mockMvc.perform(post("/api/lotti")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }

    private AuthSession registerAndLogin(String ragioneSociale, String email) throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                ragioneSociale,
                email,
                "PasswordSicura2026!",
                "IT" + Math.abs(email.hashCode()),
                "Bari"
        );

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        Long caseificioId = regJson.get("id").asLong();
        String totpSecret = regJson.get("totpSecret").asText();

        String totpCode = orologio.prossimoCodice(totpService, totpSecret);
        LoginRequest loginReq = new LoginRequest(email, "PasswordSicura2026!", totpCode);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();

        String jwt = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();
        return new AuthSession(caseificioId, jwt, totpSecret);
    }

    private record AuthSession(Long caseificioId, String jwt, String totpSecret) {
    }
}
