package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.config.BlockchainProperties;
import com.cheesechain.cheesechain.dto.InfoPiattaformaResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST pubblico che dichiara la modalità della blockchain: le pagine lo usano
 * per mostrare un avviso quando la notarizzazione è solo simulata.
 */
@RestController
@RequestMapping("/api/public/info")
@RequiredArgsConstructor
public class PublicInfoController {

    private final BlockchainProperties blockchainProperties;

    @GetMapping
    public InfoPiattaformaResponse getInfo() {
        return new InfoPiattaformaResponse(blockchainProperties.getNetworkMode());
    }
}
