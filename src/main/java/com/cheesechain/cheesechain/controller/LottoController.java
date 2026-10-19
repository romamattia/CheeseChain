package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.service.LottoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lotti")
@CrossOrigin(origins = "*")
public class LottoController {

    @Autowired
    private LottoService lottoService;

    @GetMapping
    public List<Lotto> getAllLotti() {
        return lottoService.getAllLotti();
    }

    @GetMapping("/{codiceLotto}")
    public ResponseEntity<Lotto> getLottoByCodice(@PathVariable String codiceLotto) {
        return lottoService.getLottoByCodice(codiceLotto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public Lotto creaLotto(@RequestBody Lotto lotto) {
        return lottoService.salvaLotto(lotto);
    }
}