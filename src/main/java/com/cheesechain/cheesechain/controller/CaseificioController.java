package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.CaseificioProfileResponse;
import com.cheesechain.cheesechain.dto.UpdateAnagraficaRequest;
import com.cheesechain.cheesechain.dto.UpdatePianoRequest;
import com.cheesechain.cheesechain.service.CaseificioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST protetto da JWT per profilo e abbonamento SaaS del caseificio autenticato (FR-U4).
 */
@RestController
@RequestMapping("/api/caseificio")
@RequiredArgsConstructor
public class CaseificioController {

    private final CaseificioService caseificioService;

    @GetMapping("/me")
    public ResponseEntity<CaseificioProfileResponse> getProfilo(Authentication authentication) {
        return ResponseEntity.ok(caseificioService.getProfilo(authentication.getName()));
    }

    @PutMapping("/me")
    public ResponseEntity<CaseificioProfileResponse> aggiornaAnagrafica(
            Authentication authentication,
            @Valid @RequestBody UpdateAnagraficaRequest request) {
        return ResponseEntity.ok(caseificioService.aggiornaAnagrafica(authentication.getName(), request));
    }

    @PutMapping("/piano")
    public ResponseEntity<CaseificioProfileResponse> aggiornaPiano(
            Authentication authentication,
            @Valid @RequestBody UpdatePianoRequest request) {
        CaseificioProfileResponse updated = caseificioService.aggiornaPiano(
                authentication.getName(),
                request.pianoSaas()
        );
        return ResponseEntity.ok(updated);
    }
}
