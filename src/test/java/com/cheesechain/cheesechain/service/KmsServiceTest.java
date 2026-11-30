package com.cheesechain.cheesechain.service;

import org.junit.jupiter.api.Test;
import org.web3j.crypto.Credentials;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KmsServiceTest {

    private static final String TEST_MASTER_KEY_BASE64 = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private final KmsService kmsService = new KmsService(TEST_MASTER_KEY_BASE64);

    @Test
    void generaWalletSegregatoCifraEDecifraConSuccesso() {
        KmsService.CustodialWallet wallet1 = kmsService.generateCustodialWallet();
        KmsService.CustodialWallet wallet2 = kmsService.generateCustodialWallet();

        assertThat(wallet1.walletAddress()).startsWith("0x").hasSize(42);
        assertThat(wallet2.walletAddress()).startsWith("0x").hasSize(42);
        assertThat(wallet1.walletAddress()).isNotEqualTo(wallet2.walletAddress());
        assertThat(wallet1.encryptedPrivateKey()).isNotBlank();

        String decryptedHex = kmsService.decryptPrivateKey(wallet1.encryptedPrivateKey());
        assertThat(decryptedHex).hasSize(64).matches("[0-9a-fA-F]{64}");
        assertThat(wallet1.encryptedPrivateKey()).doesNotContain(decryptedHex);

        Credentials credentials = Credentials.create(decryptedHex);
        assertThat(credentials.getAddress()).isEqualToIgnoringCase(wallet1.walletAddress());
    }

    @Test
    void cifraturaUsaIvCasualeDiversoOgniVolta() {
        String plainPrivateKey = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

        String encrypted1 = kmsService.encryptPrivateKey(plainPrivateKey);
        String encrypted2 = kmsService.encryptPrivateKey(plainPrivateKey);

        assertThat(encrypted1).isNotEqualTo(encrypted2);
        assertThat(kmsService.decryptPrivateKey(encrypted1)).isEqualTo(plainPrivateKey);
        assertThat(kmsService.decryptPrivateKey(encrypted2)).isEqualTo(plainPrivateKey);
    }

    @Test
    void manomissioneCiphertextFallisceTagAutenticazioneGcm() {
        KmsService.CustodialWallet wallet = kmsService.generateCustodialWallet();
        byte[] raw = Base64.getDecoder().decode(wallet.encryptedPrivateKey());
        raw[raw.length - 1] ^= 0x01;
        String tampered = Base64.getEncoder().encodeToString(raw);

        assertThatThrownBy(() -> kmsService.decryptPrivateKey(tampered))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("decifrare");
    }

    @Test
    void chiaveMasterMancanteONonValidaSollevaErrore() {
        KmsService missingKeyKms = new KmsService("");
        assertThatThrownBy(missingKeyKms::generateCustodialWallet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("master-key");

        KmsService wrongLengthKms = new KmsService(Base64.getEncoder().encodeToString("troppo-corta".getBytes()));
        assertThatThrownBy(wrongLengthKms::generateCustodialWallet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 byte");
    }
}
