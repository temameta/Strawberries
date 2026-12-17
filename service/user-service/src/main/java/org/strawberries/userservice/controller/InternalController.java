package org.strawberries.userservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/internal")
public class InternalController {

    // ✅ Доступно клиенту с ролью SERVICE
    @GetMapping("/health")
    @PreAuthorize("hasRole('SERVICE')")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK — service access granted");
    }

    // ✅ Только ADMIN
    @GetMapping("/admin/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> adminStats() {
        return ResponseEntity.ok("Stats — admin access granted");
    }
}