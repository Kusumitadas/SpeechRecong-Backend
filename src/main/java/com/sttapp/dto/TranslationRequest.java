package com.sttapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class TranslationRequest {

    @NotNull(message = "Transcription ID is required.")
    private Long transcriptionId;

    @NotBlank(message = "Target language code is required.")
    private String languageCode;

    public TranslationRequest() {
    }

    public TranslationRequest(Long transcriptionId, String languageCode) {
        this.transcriptionId = transcriptionId;
        this.languageCode = languageCode;
    }

    public Long getTranscriptionId() {
        return transcriptionId;
    }

    public void setTranscriptionId(Long transcriptionId) {
        this.transcriptionId = transcriptionId;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public void setLanguageCode(String languageCode) {
        this.languageCode = languageCode;
    }
}
