package com.ticketwar.backend.global.controller;

import com.ticketwar.backend.global.docs.SecureProbeApiDocs;
import com.ticketwar.backend.global.dto.SecureProbeResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SecureProbeController implements SecureProbeApiDocs {

    @GetMapping("/secure/probe")
    @Override
    public ResponseEntity<SecureProbeResponseDto> secureProbe() {
        return ResponseEntity.ok(new SecureProbeResponseDto("authenticated"));
    }
}
