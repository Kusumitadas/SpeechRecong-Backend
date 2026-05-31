package com.sttapp.controller;

import com.sttapp.dto.TranslationRequest;
import com.sttapp.dto.TranslationResponse;
import com.sttapp.service.TranslationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/translations")
public class TranslationController {

    @Autowired
    private TranslationService translationService;

    @PostMapping
    public ResponseEntity<?> translateTranscription(@Valid @RequestBody TranslationRequest request, Principal principal) {
        try {
            String email = principal.getName();
            TranslationResponse response = translationService.translateTranscription(
                    request.getTranscriptionId(),
                    request.getLanguageCode(),
                    email
            );
            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("message", ex.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }
}
