package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.ReportMensileResponse;
import com.cheesechain.cheesechain.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST protetto da JWT per la reportistica mensile e i costi Gas Fees (FR-U5).
 */
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/mensile")
    public ResponseEntity<ReportMensileResponse> getReportMensile(
            Authentication authentication,
            @RequestParam(value = "anno", required = false) Integer anno,
            @RequestParam(value = "mese", required = false) Integer mese) {
        return ResponseEntity.ok(reportService.getReportMensile(authentication.getName(), anno, mese));
    }
}
