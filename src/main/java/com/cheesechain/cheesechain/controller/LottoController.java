package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.service.LottoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lotti")
public class LottoController {

    @Autowired
    private LottoService lottoService;

    // GET /api/lotti -> Restituisce tutti i lotti
    @GetMapping
    public List<Lotto> getAllLotti() {
        return lottoService.getAllLotti();
    }

    // GET /api/lotti/LOTTO-2026-001 -> Simula la scansione QR Code del consumatore
    @GetMapping("/{codiceLotto}")
    public ResponseEntity<Lotto> getLottoByCodice(@PathVariable String codiceLotto) {
        return lottoService.getLottoByCodice(codiceLotto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // POST /api/lotti -> Crea un nuovo lotto
    @PostMapping
    public Lotto creaLotto(@RequestBody Lotto lotto) {
        return lottoService.salvaLotto(lotto);
    }
}