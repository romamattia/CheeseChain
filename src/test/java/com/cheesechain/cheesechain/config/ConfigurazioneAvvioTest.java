package com.cheesechain.cheesechain.config;

import com.cheesechain.cheesechain.service.JwtService;
import com.cheesechain.cheesechain.service.KmsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** Una configurazione sbagliata deve bloccare l'avvio, non emergere durante l'uso (S11, S13). */
class ConfigurazioneAvvioTest {

    @Configuration
    @EnableConfigurationProperties(BlockchainProperties.class)
    @Import({KmsService.class, JwtService.class})
    static class ConfigurazioneMinima {
    }

    private final ApplicationContextRunner avvio = new ApplicationContextRunner()
            .withUserConfiguration(ConfigurazioneMinima.class)
            .withPropertyValues(
                    "cheesechain.kms.master-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                    "cheesechain.jwt.secret=SegretoDiTestLungoAlmenoTrentaduecaratteri",
                    "cheesechain.blockchain.mode=mock");

    @Test
    void configurazioneValidaSiAvviaEAccettaMaiuscoleEMinuscole() {
        avvio.run(contesto -> assertThat(contesto).hasNotFailed());
        avvio.withPropertyValues("cheesechain.blockchain.mode=Real").run(contesto ->
                assertThat(contesto.getBean(BlockchainProperties.class).isRealMode()).isTrue());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "cheesechain.blockchain.mode=rael",
            "cheesechain.blockchain.mode=",
            "cheesechain.blockchain.eth-eur-rate=0",
            "cheesechain.kms.master-key=",
            "cheesechain.kms.master-key=dHJvcHBvIGNvcnRh",
            "cheesechain.kms.master-key=SOSTITUISCI_CON_CHIAVE_BASE64_32_BYTE",
            "cheesechain.jwt.secret=",
            "cheesechain.jwt.secret=corto"
    })
    void configurazioneErrataBloccaLAvvio(String proprieta) {
        avvio.withPropertyValues(proprieta).run(contesto -> assertThat(contesto).hasFailed());
    }
}
