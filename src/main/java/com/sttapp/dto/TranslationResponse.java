package com.sttapp.dto;

import java.time.LocalDateTime;

public class TranslationResponse {
    private Long id;
    private String targetLanguage;
    private String languageCode;
    private String translatedText;
    private LocalDateTime createdAt;

    public TranslationResponse() {
    }

    public TranslationResponse(Long id, String targetLanguage, String languageCode, String translatedText, LocalDateTime createdAt) {
        this.id = id;
        this.targetLanguage = targetLanguage;
        this.languageCode = languageCode;
        this.translatedText = translatedText;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTargetLanguage() {
        return targetLanguage;
    }

    public void setTargetLanguage(String targetLanguage) {
        this.targetLanguage = targetLanguage;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public void setLanguageCode(String languageCode) {
        this.languageCode = languageCode;
    }

    public String getTranslatedText() {
        return translatedText;
    }

    public void setTranslatedText(String translatedText) {
        this.translatedText = translatedText;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
