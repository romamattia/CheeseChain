package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.VerificaPubblicaResponse;
import com.cheesechain.cheesechain.service.VerificaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST pubblico (senza JWT) per la verifica B2C dell'autenticità dei lotti (FR-U3, FR-S5).
 */
@RestController
@RequestMapping("/api/public/verifica")
@RequiredArgsConstructor
public class PublicVerificaController {

    private final VerificaService verificaService;

    @GetMapping("/{codiceLotto}")
    public ResponseEntity<VerificaPubblicaResponse> verificaLotto(@PathVariable String codiceLotto) {
        return ResponseEntity.ok(verificaService.verificaLotto(codiceLotto));
    }
}
