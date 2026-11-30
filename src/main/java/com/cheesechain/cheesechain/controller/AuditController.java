package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.AuditLogResponse;
import com.cheesechain.cheesechain.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
