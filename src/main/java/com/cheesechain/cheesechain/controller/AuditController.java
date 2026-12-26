package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.AuditLogResponse;
import com.cheesechain.cheesechain.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Controller REST protetto da JWT per la consultazione dei log di audit 2FA/KMS (FR-S6).
 */
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<List<AuditLogResponse>> getAuditLogs(Authentication authentication) {
        return ResponseEntity.ok(auditLogService.getAuditByEmail(authentication.getName()));
    }

    /** Scarica il registro in CSV; riservato al piano CONSORZIO (403 per gli altri piani). */
    @GetMapping("/export")
    public ResponseEntity<byte[]> esportaCsv(Authentication authentication) {
        byte[] csv = auditLogService.esportaCsv(authentication.getName()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"cheesechain-audit.csv\"")
                .cacheControl(CacheControl.noStore())
                .body(csv);
    }
}
