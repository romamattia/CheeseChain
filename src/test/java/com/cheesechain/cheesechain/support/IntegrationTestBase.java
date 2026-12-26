package com.cheesechain.cheesechain.support;

import com.cheesechain.cheesechain.config.BlockchainProperties;
import com.cheesechain.cheesechain.config.ModalitaBlockchain;
import com.cheesechain.cheesechain.dto.LoginRequest;
import com.cheesechain.cheesechain.dto.RegisterRequest;
import com.cheesechain.cheesechain.repository.AuditLogRepository;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import com.cheesechain.cheesechain.repository.LottoRepository;
import com.cheesechain.cheesechain.service.BlockchainService;
import com.cheesechain.cheesechain.service.TotpService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base comune dei test che riproducono i problemi trovati nell'audit:
 * prepara un database pulito, un contratto simulato e le operazioni ricorrenti (registrazione, login, lotti).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({IntegrationTestBase.RegistroFintoConfig.class, OrologioDiTest.Config.class})
public abstract class IntegrationTestBase {

    protected static final String PASSWORD = "PasswordSicura2026!";

    @TestConfiguration
    static class RegistroFintoConfig {
        @Bean
        @Primary
        RegistroFinto registroFinto() {
            return new RegistroFinto();
        }
    }

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected CaseificioRepository caseificioRepository;
    @Autowired
    protected LottoRepository lottoRepository;
    @Autowired
    protected AuditLogRepository auditLogRepository;
    @Autowired
    protected TotpService totpService;
    @Autowired
    protected BlockchainService blockchainService;
    @Autowired
    protected BlockchainProperties blockchainProperties;
    @Autowired
    protected RegistroFinto registro;
    @Autowired
    protected OrologioDiTest orologio;

    @BeforeEach
    void preparaAmbiente() {
        registro.reset();
        orologio.azzera();
        usaMock();
        blockchainService.clearMockRegistry();
        auditLogRepository.deleteAll();
        lottoRepository.deleteAll();
        caseificioRepository.deleteAll();
    }

    protected void usaMock() {
        blockchainProperties.setMode(ModalitaBlockchain.MOCK);
    }

    protected void usaReal() {
        blockchainProperties.setMode(ModalitaBlockchain.REAL);
        blockchainProperties.setContractAddress("0x1111111111111111111111111111111111111111");
    }

    /** Codice OTP nuovo, valido per la prossima operazione. */
    protected String otp(Sessione sessione) {
        return orologio.prossimoCodice(totpService, sessione.totpSecret());
    }

    protected Sessione registraELogin(String email) throws Exception {
        RegisterRequest registrazione = new RegisterRequest("Caseificio Test", email, PASSWORD, null, "Bari");
        JsonNode json = leggi(postJson("/api/auth/register", null, registrazione).andExpect(status().isCreated()));
        Sessione senzaToken = new Sessione(json.get("id").asLong(), email, null,
                json.get("totpSecret").asText(), json.get("walletAddress").asText());

        JsonNode login = leggi(postJson("/api/auth/login", null, new LoginRequest(email, PASSWORD, otp(senzaToken)))
                .andExpect(status().isOk()));
        return new Sessione(senzaToken.id(), email, login.get("token").asText(),
                senzaToken.totpSecret(), senzaToken.wallet());
    }

    /** Corpo JSON valido per creare un lotto; i singoli test cambiano solo il campo che interessa. */
    protected Map<String, Object> corpoLotto(String codice, String totpCode) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("codiceLotto", codice);
        corpo.put("tipoFormaggio", "Mozzarella");
        corpo.put("dataProduzione", "2026-11-30");
        corpo.put("quantitaKg", 12.5);
        corpo.put("note", "Latte crudo");
        corpo.put("totpCode", totpCode);
        return corpo;
    }

    protected ResultActions creaLotto(Sessione sessione, String codice) throws Exception {
        return postJson("/api/lotti", sessione, corpoLotto(codice, otp(sessione)));
    }

    protected ResultActions verifica(String codice) throws Exception {
        return mockMvc.perform(get("/api/public/verifica/" + codice)).andExpect(status().isOk());
    }

    protected ResultActions postJson(String url, Sessione sessione, Object corpo) throws Exception {
        return esegui(post(url), sessione, corpo);
    }

    protected ResultActions esegui(MockHttpServletRequestBuilder richiesta, Sessione sessione, Object corpo) throws Exception {
        if (sessione != null) {
            richiesta.header("Authorization", "Bearer " + sessione.jwt());
        }
        if (corpo != null) {
            richiesta.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(corpo));
        }
        return mockMvc.perform(richiesta);
    }

    /** Esegue le richieste in parallelo e restituisce gli stati HTTP ottenuti. */
    protected List<Integer> eseguiInsieme(List<Callable<Integer>> richieste) throws Exception {
        ExecutorService esecutore = Executors.newFixedThreadPool(richieste.size());
        try {
            List<Integer> stati = new ArrayList<>();
            for (Future<Integer> futuro : esecutore.invokeAll(richieste)) {
                stati.add(futuro.get());
            }
            return stati;
        } finally {
            esecutore.shutdown();
        }
    }

    protected JsonNode leggi(ResultActions risultato) throws Exception {
        return objectMapper.readTree(risultato.andReturn().getResponse().getContentAsString());
    }

    public record Sessione(Long id, String email, String jwt, String totpSecret, String wallet) {
    }
}
