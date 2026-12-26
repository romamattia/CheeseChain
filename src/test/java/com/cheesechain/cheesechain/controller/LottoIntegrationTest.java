package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.config.BlockchainProperties;
import com.cheesechain.cheesechain.config.ModalitaBlockchain;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.RicevutaRegistrazione;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.OnChainLottoRecord;
import com.cheesechain.cheesechain.dto.CreateLottoRequest;
import com.cheesechain.cheesechain.dto.LoginRequest;
import com.cheesechain.cheesechain.dto.RegisterRequest;
import com.cheesechain.cheesechain.dto.RetryLottoRequest;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import com.cheesechain.cheesechain.model.AuditLog;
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
import com.cheesechain.cheesechain.support.OrologioDiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(OrologioDiTest.Config.class)
class LottoIntegrationTest {

    private static final AtomicBoolean SIMULATE_RPC_DOWN = new AtomicBoolean(false);

    @TestConfiguration
    static class TestRegistryConfig {
        @Bean
        @Primary
        CheeseChainRegistryContract testCheeseChainRegistryContract() {
            return new CheeseChainRegistryContract() {
                @Override
                public RicevutaRegistrazione registraLotto(Web3j web3j,
                                                                 Credentials credentials,
                                                                 long chainId,
                                                                 String contractAddress,
                                                                 String codiceLotto,
                                                                 String dataHashSha256) {
                    if (SIMULATE_RPC_DOWN.get()) {
                        throw new BlockchainUnavailableException("Nodo RPC Ganache non raggiungibile (simulazione test)");
                    }
                    return super.registraLotto(web3j, credentials, chainId, contractAddress, codiceLotto, dataHashSha256);
                }

                @Override
                public OnChainLottoRecord getLottoHash(Web3j web3j,
                                                       String contractAddress,
                                                       String produttore,
                                                       String codiceLotto) {
                    if (SIMULATE_RPC_DOWN.get()) {
                        throw new BlockchainUnavailableException("Nodo RPC Ganache non raggiungibile (simulazione test)");
                    }
                    return super.getLottoHash(web3j, contractAddress, produttore, codiceLotto);
                }
            };
        }
    }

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

    @Autowired
    private BlockchainProperties blockchainProperties;

    @BeforeEach
    void setUp() {
        SIMULATE_RPC_DOWN.set(false);
        blockchainProperties.setMode(ModalitaBlockchain.MOCK);
        blockchainService.clearMockRegistry();
        auditLogRepository.deleteAll();
        lottoRepository.deleteAll();
        caseificioRepository.deleteAll();
    }

    @Test
    void creazioneLottoCon2faValidaNotarizzaConSuccessoERicercaFunziona() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Puglia", "puglia@caseificio.it");
        String totpCode = orologio.prossimoCodice(totpService, session.totpSecret());

        CreateLottoRequest request = new CreateLottoRequest(
                "LOTTO-2026-101",
                "Burrata di Andria IGP",
                LocalDate.of(2026, 11, 30),
                new BigDecimal("42.5"),
                "Latte crudo 100% locale",
                totpCode
        );

        MvcResult result = mockMvc.perform(post("/api/lotti")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codiceLotto").value("LOTTO-2026-101"))
                .andExpect(jsonPath("$.tipoFormaggio").value("Burrata di Andria IGP"))
                .andExpect(jsonPath("$.stato").value("NOTARIZED"))
                .andExpect(jsonPath("$.dataHashSha256").value(org.hamcrest.Matchers.matchesPattern("^[0-9a-f]{64}$")))
                .andExpect(jsonPath("$.txHash").value(org.hamcrest.Matchers.matchesPattern("^0x[0-9a-f]{64}$")))
                .andExpect(jsonPath("$.gasUsed").value(90000))
                .andExpect(jsonPath("$.gasCostEur").value(0.003))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String dataHash = body.get("dataHashSha256").asText();
        String txHash = body.get("txHash").asText();

        // Verifica coerenza memoria mock on-chain (predisposta per Blocco 4)
        OnChainLottoRecord onChain = blockchainService.getLottoHash(session.walletAddress(), "LOTTO-2026-101");
        assertThat(onChain.exists()).isTrue();
        assertThat(onChain.hashDati()).isEqualTo(dataHash);
        assertThat(onChain.produttore()).isEqualToIgnoringCase(session.walletAddress());

        // Verifica AuditLog NOTARIZE_AUTHORIZED
        List<AuditLog> logs = auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(session.caseificioId());
        assertThat(logs.get(0).getAzione()).isEqualTo("NOTARIZE_AUTHORIZED");
        assertThat(logs.get(0).getEsito()).isEqualTo("SUCCESS");
        assertThat(logs.get(0).getCodiceLotto()).isEqualTo("LOTTO-2026-101");
        assertThat(logs.get(0).getTxHash()).isEqualTo(txHash);

        // Verifica GET /api/lotti e filtro ?q= case-insensitive
        mockMvc.perform(get("/api/lotti")
                        .header("Authorization", "Bearer " + session.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codiceLotto").value("LOTTO-2026-101"));

        mockMvc.perform(get("/api/lotti")
                        .param("q", "burrata")
                        .header("Authorization", "Bearer " + session.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/lotti")
                        .param("q", "inesistente")
                        .header("Authorization", "Bearer " + session.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void creazioneLottoCon2faErrataRestituisce401ERegistraAuditFailure() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Bari", "bari@caseificio.it");
        String validCode = orologio.prossimoCodice(totpService, session.totpSecret());
        String wrongCode = validCode.equals("000000") ? "999999" : "000000";

        CreateLottoRequest request = new CreateLottoRequest(
                "LOTTO-2026-2FA-ERR",
                "Mozzarella Fior di Latte",
                LocalDate.of(2026, 11, 30),
                new BigDecimal("15.0"),
                null,
                wrongCode
        );

        mockMvc.perform(post("/api/lotti")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        assertThat(lottoRepository.existsByCodiceLotto("LOTTO-2026-2FA-ERR")).isFalse();

        List<AuditLog> logs = auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(session.caseificioId());
        assertThat(logs.get(0).getAzione()).isEqualTo("NOTARIZE_2FA_FAIL");
        assertThat(logs.get(0).getEsito()).isEqualTo("FAILURE");
        assertThat(logs.get(0).getCodiceLotto()).isEqualTo("LOTTO-2026-2FA-ERR");
    }

    @Test
    void creazioneLottoOltreSogliaPianoSaasRestituisce403() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Limite", "limite@caseificio.it");
        Caseificio caseificio = caseificioRepository.findById(session.caseificioId()).orElseThrow();

        // Il piano BASE consente massimo 100 lotti/mese
        for (int i = 1; i <= 100; i++) {
            lottoRepository.save(Lotto.builder()
                    .codiceLotto("LOTTO-SEED-" + i)
                    .tipoFormaggio("Scamorza")
                    .dataProduzione(LocalDate.now())
                    .quantitaKg(new BigDecimal("10.0"))
                    .produttoreRagioneSociale("Caseificio Limite")
                    .dataHashSha256("a".repeat(64))
                    .stato(StatoNotarizzazione.NOTARIZED)
                    .caseificio(caseificio)
                    .build());
        }

        String totpCode = orologio.prossimoCodice(totpService, session.totpSecret());
        CreateLottoRequest request = new CreateLottoRequest(
                "LOTTO-2026-OVER-LIMIT",
                "Scamorza Affumicata",
                LocalDate.now(),
                new BigDecimal("10.0"),
                null,
                totpCode
        );

        mockMvc.perform(post("/api/lotti")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("100")));
    }

    @Test
    void simulazioneErroreRpcSalvaPendingOnChainERetryCompletaNotarizzazione() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Resiliente", "resiliente@caseificio.it");
        String totpCode = orologio.prossimoCodice(totpService, session.totpSecret());

        // Attiva modalità real con simulazione nodo RPC non raggiungibile
        blockchainProperties.setMode(ModalitaBlockchain.REAL);
        blockchainProperties.setContractAddress("0x1111111111111111111111111111111111111111");
        SIMULATE_RPC_DOWN.set(true);

        CreateLottoRequest request = new CreateLottoRequest(
                "LOTTO-2026-RPC-DOWN",
                "Caciocavallo Silano DOP",
                LocalDate.of(2026, 11, 30),
                new BigDecimal("30.0"),
                "Stagionatura in grotta",
                totpCode
        );

        mockMvc.perform(post("/api/lotti")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.codiceLotto").value("LOTTO-2026-RPC-DOWN"))
                .andExpect(jsonPath("$.stato").value("PENDING_ONCHAIN"))
                .andExpect(jsonPath("$.txHash").isEmpty())
                .andExpect(jsonPath("$.messaggio").value(org.hamcrest.Matchers.containsString("retry")));

        Lotto pendingLotto = lottoRepository.findByCodiceLotto("LOTTO-2026-RPC-DOWN").orElseThrow();
        assertThat(pendingLotto.getStato()).isEqualTo(StatoNotarizzazione.PENDING_ONCHAIN);

        List<AuditLog> logsAfterFail = auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(session.caseificioId());
        assertThat(logsAfterFail.get(0).getAzione()).isEqualTo("NOTARIZE_PENDING_RPC");
        assertThat(logsAfterFail.get(0).getEsito()).isEqualTo("FAILURE");

        // Ripristina nodo disponibile (modalità mock) ed esegue retry
        SIMULATE_RPC_DOWN.set(false);
        blockchainProperties.setMode(ModalitaBlockchain.MOCK);

        mockMvc.perform(post("/api/lotti/LOTTO-2026-RPC-DOWN/retry")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoRetry(session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codiceLotto").value("LOTTO-2026-RPC-DOWN"))
                .andExpect(jsonPath("$.stato").value("NOTARIZED"))
                .andExpect(jsonPath("$.txHash").value(org.hamcrest.Matchers.matchesPattern("^0x[0-9a-f]{64}$")));

        Lotto notarizedLotto = lottoRepository.findByCodiceLotto("LOTTO-2026-RPC-DOWN").orElseThrow();
        assertThat(notarizedLotto.getStato()).isEqualTo(StatoNotarizzazione.NOTARIZED);
        assertThat(notarizedLotto.getTxHash()).startsWith("0x");

        List<AuditLog> logsAfterRetry = auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(session.caseificioId());
        assertThat(logsAfterRetry.get(0).getAzione()).isEqualTo("NOTARIZE_RETRY");
        assertThat(logsAfterRetry.get(0).getEsito()).isEqualTo("SUCCESS");

        // Un ulteriore retry su un lotto già NOTARIZED deve restituire 400
        mockMvc.perform(post("/api/lotti/LOTTO-2026-RPC-DOWN/retry")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoRetry(session)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void downloadQrCodePngEIsolamentoMultiTenant() throws Exception {
        AuthSession tenant1 = registerAndLogin("Caseificio Uno", "uno@caseificio.it");
        AuthSession tenant2 = registerAndLogin("Caseificio Due", "due@caseificio.it");

        String totpCode1 = orologio.prossimoCodice(totpService, tenant1.totpSecret());
        CreateLottoRequest request = new CreateLottoRequest(
                "LOTTO-TENANT-1",
                "Ricotta Forte",
                LocalDate.of(2026, 11, 30),
                new BigDecimal("8.0"),
                null,
                totpCode1
        );

        mockMvc.perform(post("/api/lotti")
                        .header("Authorization", "Bearer " + tenant1.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // Download QR valido per il proprietario
        MvcResult qrResult = mockMvc.perform(get("/api/lotti/LOTTO-TENANT-1/qr")
                        .header("Authorization", "Bearer " + tenant1.jwt()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn();

        byte[] png = qrResult.getResponse().getContentAsByteArray();
        assertThat(png.length).isGreaterThan(100);
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(png[1]).isEqualTo((byte) 0x50);
        assertThat(png[2]).isEqualTo((byte) 0x4E);
        assertThat(png[3]).isEqualTo((byte) 0x47);

        // Isolamento multi-tenant: tenant2 non vede i lotti né può scaricare QR o fare retry su lotti di tenant1
        mockMvc.perform(get("/api/lotti")
                        .header("Authorization", "Bearer " + tenant2.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/lotti/LOTTO-TENANT-1/qr")
                        .header("Authorization", "Bearer " + tenant2.jwt()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/lotti/LOTTO-TENANT-1/retry")
                        .header("Authorization", "Bearer " + tenant2.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoRetry(tenant2)))
                .andExpect(status().isNotFound());
    }

    private String corpoRetry(AuthSession session) throws Exception {
        return objectMapper.writeValueAsString(
                new RetryLottoRequest(orologio.prossimoCodice(totpService, session.totpSecret())));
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
        String walletAddress = regJson.get("walletAddress").asText();

        String totpCode = orologio.prossimoCodice(totpService, totpSecret);
        LoginRequest loginReq = new LoginRequest(email, "PasswordSicura2026!", totpCode);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();

        String jwt = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();
        return new AuthSession(caseificioId, jwt, totpSecret, walletAddress);
    }

    private record AuthSession(Long caseificioId, String jwt, String totpSecret, String walletAddress) {
    }
}
