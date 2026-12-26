package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.CreateLottoRequest;
import com.cheesechain.cheesechain.dto.LottoResponse;
import com.cheesechain.cheesechain.dto.RetryLottoRequest;
import com.cheesechain.cheesechain.service.LottoService;
import com.cheesechain.cheesechain.service.LottoService.LottoOperationResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller REST protetto da JWT per creazione, ricerca, retry notarizzazione e QR Code dei lotti (FR-U2, FR-S4).
 */
@RestController
@RequestMapping("/api/lotti")
@RequiredArgsConstructor
public class LottoController {

    private final LottoService lottoService;

    @GetMapping
    public ResponseEntity<List<LottoResponse>> getLotti(
            Authentication authentication,
            @RequestParam(value = "q", required = false) String query) {
        return ResponseEntity.ok(lottoService.getLotti(authentication.getName(), query));
    }

    @PostMapping
    public ResponseEntity<LottoResponse> creaLotto(
            Authentication authentication,
            @Valid @RequestBody CreateLottoRequest request) {
        LottoOperationResult result = lottoService.creaLotto(authentication.getName(), request);
        return ResponseEntity.status(result.status()).body(result.response());
    }

    @PostMapping("/{codiceLotto}/retry")
    public ResponseEntity<LottoResponse> retryNotarizzazione(
            Authentication authentication,
            @PathVariable String codiceLotto,
            @Valid @RequestBody RetryLottoRequest request) {
        LottoOperationResult result = lottoService.retryNotarizzazione(
                authentication.getName(), codiceLotto, request.totpCode());
        return ResponseEntity.status(result.status()).body(result.response());
    }

    @GetMapping(value = "/{codiceLotto}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getQrCode(
            Authentication authentication,
            @PathVariable String codiceLotto) {
        byte[] pngBytes = lottoService.generaQrCode(authentication.getName(), codiceLotto);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(pngBytes);
    }
}
