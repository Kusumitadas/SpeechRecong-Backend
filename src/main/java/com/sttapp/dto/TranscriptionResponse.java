package com.sttapp.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TranscriptionResponse {
    private Long id;
    private String audioFile;
    private String transcript;
    private LocalDateTime createdAt;
    private List<TranslationResponse> translations = new ArrayList<>();

    public TranscriptionResponse() {
    }

    public TranscriptionResponse(Long id, String audioFile, String transcript, LocalDateTime createdAt) {
        this.id = id;
        this.audioFile = audioFile;
        this.transcript = transcript;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAudioFile() {
        return audioFile;
    }

    public void setAudioFile(String audioFile) {
        this.audioFile = audioFile;
    }

    public String getTranscript() {
        return transcript;
    }

    public void setTranscript(String transcript) {
        this.transcript = transcript;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<TranslationResponse> getTranslations() {
        return translations;
    }

    public void setTranslations(List<TranslationResponse> translations) {
        this.translations = translations;
    }
}
