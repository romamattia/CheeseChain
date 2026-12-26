package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.config.BlockchainProperties;
import com.cheesechain.cheesechain.config.ModalitaBlockchain;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract;
import com.cheesechain.cheesechain.dto.CreateLottoRequest;
import com.cheesechain.cheesechain.dto.LoginRequest;
import com.cheesechain.cheesechain.dto.RegisterRequest;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.PianoSaaS;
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
import org.web3j.protocol.Web3j;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(OrologioDiTest.Config.class)
class PublicVerificaIntegrationTest {

    private static final AtomicBoolean SIMULATE_READ_RPC_DOWN = new AtomicBoolean(false);

    @TestConfiguration
    static class TestReadRegistryConfig {
        @Bean
        @Primary
        CheeseChainRegistryContract publicVerificaTestRegistryContract() {
            return new CheeseChainRegistryContract() {
                @Override
                public OnChainLottoRecord getLottoHash(Web3j web3j, String contractAddress, String produttore, String codiceLotto) {
                    if (SIMULATE_READ_RPC_DOWN.get()) {
                        throw new BlockchainUnavailableException("Nodo RPC non raggiungibile in lettura (simulazione test)");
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
        SIMULATE_READ_RPC_DOWN.set(false);
        blockchainProperties.setMode(ModalitaBlockchain.MOCK);
        blockchainProperties.setExplorerTxBaseUrl("");
        blockchainService.clearMockRegistry();
        auditLogRepository.deleteAll();
        lottoRepository.deleteAll();
        caseificioRepository.deleteAll();
    }

    @Test
    void verificaPubblicaLottoAutenticoRestituisce200SenzaCampiSensibili() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Val d'Orcia", "valdorcia@caseificio.it");
        Caseificio caseificio = caseificioRepository.findById(session.caseificioId()).orElseThrow();
        caseificio.setPianoSaas(PianoSaaS.PRO);
        caseificioRepository.save(caseificio);

        notarizzaLotto(session, "LOTTO-2026-AUTH-01", "Pecorino Toscano DOP", 28.5, "Stagionatura 12 mesi");

        MvcResult result = mockMvc.perform(get("/api/public/verifica/LOTTO-2026-AUTH-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autentico").value(true))
                .andExpect(jsonPath("$.statoVerifica").value("AUTHENTIC"))
                .andExpect(jsonPath("$.codiceLotto").value("LOTTO-2026-AUTH-01"))
                .andExpect(jsonPath("$.tipoFormaggio").value("Pecorino Toscano DOP"))
                .andExpect(jsonPath("$.quantitaKg").value(28.5))
                .andExpect(jsonPath("$.note").value("Stagionatura 12 mesi"))
                .andExpect(jsonPath("$.ragioneSociale").value("Caseificio Val d'Orcia"))
                .andExpect(jsonPath("$.localita").value("Siena"))
                .andExpect(jsonPath("$.pianoSaas").value("PRO"))
                .andExpect(jsonPath("$.walletAddress").value(session.walletAddress()))
                .andExpect(jsonPath("$.networkMode").value("mock"))
                .andExpect(jsonPath("$.timestampOnChain").isNotEmpty())
                .andExpect(jsonPath("$.txHash").isNotEmpty())
                .andExpect(jsonPath("$.explorerTxUrl").value(org.hamcrest.Matchers.nullValue()))
                .andReturn();

        String rawJson = result.getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(rawJson);

        assertThat(json.get("hashDbRicalcolato").asText())
                .isEqualToIgnoringCase(json.get("hashOnChain").asText());
        assertThat(json.get("produttoreOnChain").asText())
                .isEqualToIgnoringCase(session.walletAddress());

        // Verifica assenza assoluta di campi sensibili nella risposta pubblica B2C
        assertThat(rawJson).doesNotContain("passwordHash");
        assertThat(rawJson).doesNotContain("encryptedPrivateKey");
        assertThat(rawJson).doesNotContain("totpSecret");
        assertThat(rawJson).doesNotContain("email");
        assertThat(rawJson).doesNotContain("valdorcia@caseificio.it");
        assertThat(rawJson).doesNotContain(session.totpSecret());
    }

    @Test
    void testAntiManomissioneRilevaAlterazioneSulDatabaseERestituisceTampered() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Gargano", "gargano@caseificio.it");
        notarizzaLotto(session, "LOTTO-2026-TAMPER-01", "Caciocavallo Podolico", 15.0, "Pascolo naturale");

        // Simula attacco sul database alterando direttamente i dati off-chain dopo la notarizzazione
        Lotto lottoDb = lottoRepository.findByCodiceLotto("LOTTO-2026-TAMPER-01").orElseThrow();
        lottoDb.setTipoFormaggio("Formaggio Contraffatto Industriale");
        lottoDb.setQuantitaKg(new BigDecimal("999.00"));
        lottoRepository.save(lottoDb);

        MvcResult result = mockMvc.perform(get("/api/public/verifica/LOTTO-2026-TAMPER-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autentico").value(false))
                .andExpect(jsonPath("$.statoVerifica").value("TAMPERED"))
                .andExpect(jsonPath("$.tipoFormaggio").value("Formaggio Contraffatto Industriale"))
                .andExpect(jsonPath("$.quantitaKg").value(999.0))
                .andExpect(jsonPath("$.messaggio").value(containsString("Manomissione")))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("hashDbRicalcolato").asText())
                .isNotEqualToIgnoringCase(json.get("hashOnChain").asText());
    }

    @Test
    void verificaLottoPendingOnChainRestituisce200ConStatoPending() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Pending", "pending@caseificio.it");
        Caseificio caseificio = caseificioRepository.findById(session.caseificioId()).orElseThrow();

        lottoRepository.save(Lotto.builder()
                .codiceLotto("LOTTO-2026-PEND-01")
                .tipoFormaggio("Mozzarella di Bufala")
                .dataProduzione(LocalDate.of(2026, 11, 30))
                .quantitaKg(new BigDecimal("12.0"))
                .produttoreRagioneSociale("Caseificio Pending")
                .note("In coda RPC")
                .dataHashSha256("b".repeat(64))
                .stato(StatoNotarizzazione.PENDING_ONCHAIN)
                .caseificio(caseificio)
                .build());

        mockMvc.perform(get("/api/public/verifica/LOTTO-2026-PEND-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autentico").value(false))
                .andExpect(jsonPath("$.statoVerifica").value("PENDING"))
                .andExpect(jsonPath("$.codiceLotto").value("LOTTO-2026-PEND-01"))
                .andExpect(jsonPath("$.hashDbRicalcolato").isNotEmpty())
                .andExpect(jsonPath("$.hashOnChain").isEmpty());
    }

    @Test
    void verificaConNodoRpcNonRaggiungibileRestituisce200ConStatoRpcUnavailable() throws Exception {
        AuthSession session = registerAndLogin("Caseificio Rete", "rete@caseificio.it");
        notarizzaLotto(session, "LOTTO-2026-RPC-01", "Provolone Valpadana", 20.0, null);

        blockchainProperties.setMode(ModalitaBlockchain.REAL);
        blockchainProperties.setContractAddress("0x1111111111111111111111111111111111111111");
        blockchainProperties.setExplorerTxBaseUrl("https://sepolia.etherscan.io/tx/");
        SIMULATE_READ_RPC_DOWN.set(true);

        mockMvc.perform(get("/api/public/verifica/LOTTO-2026-RPC-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autentico").value(false))
                .andExpect(jsonPath("$.statoVerifica").value("RPC_UNAVAILABLE"))
                .andExpect(jsonPath("$.networkMode").value("real"))
                .andExpect(jsonPath("$.explorerTxUrl").value(containsString("https://sepolia.etherscan.io/tx/0x")));
    }

    @Test
    void verificaCodiceInesistenteRestituisce404Json() throws Exception {
        mockMvc.perform(get("/api/public/verifica/LOTTO-INESISTENTE-999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(containsString("LOTTO-INESISTENTE-999")));
    }

    @Test
    void paginaVerificaHtmlAccessibilePubblicamenteSenzaAutenticazione() throws Exception {
        mockMvc.perform(get("/verifica.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("CheeseChain")))
                .andExpect(content().string(containsString("/api/public/verifica/")));
    }

    private void notarizzaLotto(AuthSession session,
                                String codiceLotto,
                                String tipoFormaggio,
                                double quantitaKg,
                                String note) throws Exception {
        String totpCode = orologio.prossimoCodice(totpService, session.totpSecret());
        CreateLottoRequest request = new CreateLottoRequest(
                codiceLotto,
                tipoFormaggio,
                LocalDate.of(2026, 11, 30),
                BigDecimal.valueOf(quantitaKg),
                note,
                totpCode
        );

        mockMvc.perform(post("/api/lotti")
                        .header("Authorization", "Bearer " + session.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    private AuthSession registerAndLogin(String ragioneSociale, String email) throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                ragioneSociale,
                email,
                "PasswordSicura2026!",
                "IT12345678901",
                "Siena"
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
