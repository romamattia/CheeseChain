package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.LoginRequest;
import com.cheesechain.cheesechain.dto.RegisterRequest;
import com.cheesechain.cheesechain.dto.UpdatePianoRequest;
import com.cheesechain.cheesechain.model.AuditLog;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.repository.AuditLogRepository;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import com.cheesechain.cheesechain.repository.LottoRepository;
import com.cheesechain.cheesechain.service.KmsService;
import com.cheesechain.cheesechain.service.TotpService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(OrologioDiTest.Config.class)
class AuthAndCaseificioIntegrationTest {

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
    private KmsService kmsService;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        lottoRepository.deleteAll();
        caseificioRepository.deleteAll();
    }

    @Test
    void flussoCompletoRegistrazioneLoginProfiloPianoEAudit() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                "Caseificio Valle d'Itria",
                "info@valleditria.it",
                "PasswordSicura2026!",
                "IT12345678901",
                "Martina Franca (TA)"
        );

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ragioneSociale").value("Caseificio Valle d'Itria"))
                .andExpect(jsonPath("$.email").value("info@valleditria.it"))
                .andExpect(jsonPath("$.pianoSaas").value("BASE"))
                .andExpect(jsonPath("$.walletAddress").isNotEmpty())
                .andExpect(jsonPath("$.totpSecret").isNotEmpty())
                .andExpect(jsonPath("$.totpUri").value(org.hamcrest.Matchers.startsWith("otpauth://totp/CheeseChain:info@valleditria.it")))
                .andExpect(jsonPath("$.encryptedPrivateKey").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        JsonNode registerJson = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String totpSecret = registerJson.get("totpSecret").asText();
        String walletAddress = registerJson.get("walletAddress").asText();
        Long caseificioId = registerJson.get("id").asLong();

        // Verifica che la chiave privata nel DB sia cifrata e decifrabile dal KmsService
        Caseificio persisted = caseificioRepository.findById(caseificioId).orElseThrow();
        assertThat(persisted.getEncryptedPrivateKey()).isNotBlank();
        assertThat(persisted.getPasswordHash()).startsWith("$2");
        assertThat(kmsService.decryptPrivateKey(persisted.getEncryptedPrivateKey())).hasSize(64);

        // Aggiungi un lotto nel mese corrente per verificare il conteggio in /api/caseificio/me
        lottoRepository.save(Lotto.builder()
                .codiceLotto("LOTTO-2026-TEST-01")
                .tipoFormaggio("Burrata Pugliese")
                .dataProduzione(LocalDate.now())
                .quantitaKg(new BigDecimal("25.0"))
                .produttoreRagioneSociale("Caseificio Valle d'Itria")
                .dataHashSha256("b".repeat(64))
                .caseificio(persisted)
                .build());

        // Login con codice TOTP valido
        String validTotpCode = orologio.prossimoCodice(totpService, totpSecret);
        LoginRequest loginReq = new LoginRequest("info@valleditria.it", "PasswordSicura2026!", validTotpCode);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.walletAddress").value(walletAddress))
                .andExpect(jsonPath("$.pianoSaas").value("BASE"))
                .andReturn();

        String jwt = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();

        // GET /api/caseificio/me con JWT
        mockMvc.perform(get("/api/caseificio/me")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("info@valleditria.it"))
                .andExpect(jsonPath("$.walletAddress").value(walletAddress))
                .andExpect(jsonPath("$.pianoSaas").value("BASE"))
                .andExpect(jsonPath("$.limiteLottiMensili").value(100))
                .andExpect(jsonPath("$.lottiMeseCorrente").value(1));

        // PUT /api/caseificio/piano -> PRO (500 lotti/mese)
        mockMvc.perform(put("/api/caseificio/piano")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdatePianoRequest(PianoSaaS.PRO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pianoSaas").value("PRO"))
                .andExpect(jsonPath("$.limiteLottiMensili").value(500));

        // PUT /api/caseificio/piano -> CONSORZIO (2500 lotti/mese)
        mockMvc.perform(put("/api/caseificio/piano")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdatePianoRequest(PianoSaaS.CONSORZIO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pianoSaas").value("CONSORZIO"))
                .andExpect(jsonPath("$.limiteLottiMensili").value(2500));

        // GET /api/audit -> eventi ordinati dal più recente
        MvcResult auditResult = mockMvc.perform(get("/api/audit")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andReturn();

        JsonNode auditJson = objectMapper.readTree(auditResult.getResponse().getContentAsString());
        assertThat(auditJson.get(0).get("azione").asText()).isEqualTo("PIANO_SAAS_UPDATED_CONSORZIO");
        assertThat(auditJson.get(1).get("azione").asText()).isEqualTo("PIANO_SAAS_UPDATED_PRO");
        assertThat(auditJson.get(2).get("azione").asText()).isEqualTo("LOGIN_2FA_OK");
        assertThat(auditJson.get(3).get("azione").asText()).isEqualTo("REGISTER");
    }

    @Test
    void rotteProtetteBloccanoRichiesteSenzaJwtOConTokenNonValido() throws Exception {
        mockMvc.perform(get("/api/caseificio/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(put("/api/caseificio/piano")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdatePianoRequest(PianoSaaS.PRO))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/audit")
                        .header("Authorization", "Bearer token.non.valido"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginConCodiceTotpErratoRestituisce401ERegistraAuditFailure() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                "Caseificio Murgia",
                "murgia@caseificio.it",
                "PasswordSicura2026!",
                null,
                null
        );
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        Caseificio saved = caseificioRepository.findByEmail("murgia@caseificio.it").orElseThrow();
        String validCode = orologio.prossimoCodice(
                totpService, kmsService.decryptTotpSecret(saved.getTotpSecret()));
        String wrongCode = validCode.equals("000000") ? "999999" : "000000";

        LoginRequest badTotpLogin = new LoginRequest("murgia@caseificio.it", "PasswordSicura2026!", wrongCode);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badTotpLogin)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        List<AuditLog> logs = auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(saved.getId());
        assertThat(logs).hasSize(2);
        assertThat(logs.get(0).getAzione()).isEqualTo("LOGIN_2FA_FAIL");
        assertThat(logs.get(0).getEsito()).isEqualTo("FAILURE");
    }

    @Test
    void registrazioneDuplicataRestituisce409EValidazioneRestituisce400() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                "Caseificio Duplicato",
                "dup@caseificio.it",
                "PasswordSicura2026!",
                null,
                null
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        RegisterRequest invalidReq = new RegisterRequest("", "email-non-valida", "123", null, null);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.ragioneSociale").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.email").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.password").isNotEmpty());

        // BCrypt accetta al massimo 72 byte: 73 caratteri vanno rifiutati, 72 accettati
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                "Caseificio Lungo", "lungo@caseificio.it", "a".repeat(73), null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").isNotEmpty());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                "Caseificio Lungo", "lungo@caseificio.it", "a".repeat(72), null, null))))
                .andExpect(status().isCreated());
    }
}
