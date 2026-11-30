package com.cheesechain.cheesechain.config;

import okhttp3.OkHttpClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;

import java.util.concurrent.TimeUnit;

/**
 * Configurazione del client Web3j con timeout HTTP espliciti per garantire resilienza RPC (NFR-S6).
 */
@Configuration
@EnableConfigurationProperties(BlockchainProperties.class)
public class Web3Config {

    @Bean(destroyMethod = "shutdown")
    public Web3j web3j(BlockchainProperties properties) {
        OkHttpClient httpClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        return Web3j.build(new HttpService(properties.getRpcUrl(), httpClient, false));
    }
}
