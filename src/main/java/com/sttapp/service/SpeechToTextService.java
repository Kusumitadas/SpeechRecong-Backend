package com.sttapp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

@Service
public class SpeechToTextService {

    private static final Logger logger = LoggerFactory.getLogger(SpeechToTextService.class);

    @Value("${speech.mock-mode:true}")
    private boolean mockMode;

    @Value("${assemblyai.api.key:}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    public String transcribeAudio(Path filePath, String originalFilename) {
        return transcribeAudio(filePath, originalFilename, null);
    }

    public String transcribeAudio(Path filePath, String originalFilename, String customApiKey) {
        String effectiveApiKey = (customApiKey != null && !customApiKey.trim().isEmpty()) ? customApiKey : this.apiKey;
        
        boolean useMock = mockMode;
        if (customApiKey != null && !customApiKey.trim().isEmpty()) {
            useMock = false; // Disable mock mode if a custom key is provided
        }

        if (useMock) {
            logger.info("Transcribing in MOCK MODE for file: {}", originalFilename);
            return generateMockTranscript(originalFilename);
        }

        if (effectiveApiKey == null || effectiveApiKey.trim().isEmpty() || "YOUR_ASSEMBLYAI_API_KEY".equals(effectiveApiKey)) {
            logger.warn("Mock mode is disabled but no valid AssemblyAI API key was provided. Falling back to Mock transcript.");
            return generateMockTranscript(originalFilename) + "\n\n(Note: Mock fallback triggered due to missing/invalid API key).";
        }

        try {
            logger.info("Starting AssemblyAI transcription for: {}", originalFilename);
            
            // Step 1: Upload the file to AssemblyAI
            String uploadUrl = uploadFileToAssemblyAI(filePath, effectiveApiKey);
            logger.info("File uploaded to AssemblyAI. Temp URL: {}", uploadUrl);

            // Step 2: Request transcription
            String transcriptId = requestTranscription(uploadUrl, effectiveApiKey);
            logger.info("Transcription requested. Transcript ID: {}", transcriptId);

            // Step 3: Poll for transcription result
            String transcriptText = pollForTranscript(transcriptId, effectiveApiKey);
            logger.info("Transcription completed successfully for: {}", originalFilename);
            
            return transcriptText;

        } catch (Exception e) {
            logger.error("Error during speech-to-text transcription", e);
            throw new RuntimeException("Speech recognition failed: " + e.getMessage(), e);
        }
    }

    private String uploadFileToAssemblyAI(Path filePath, String apiKeyValue) throws IOException {
        HttpHeaders headers = new HttpHeaders();
        headers.set("authorization", apiKeyValue);
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        byte[] fileBytes = Files.readAllBytes(filePath);
        HttpEntity<byte[]> requestEntity = new HttpEntity<>(fileBytes, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "https://api.assemblyai.com/v2/upload", 
                requestEntity, 
                Map.class
        );

        if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
            return (String) response.getBody().get("upload_url");
        } else {
            throw new RuntimeException("Failed to upload audio to AssemblyAI. Status: " + response.getStatusCode());
        }
    }

    private String requestTranscription(String audioUrl, String apiKeyValue) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("authorization", apiKeyValue);
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("audio_url", audioUrl);
        // Enable basic configuration like punctuate and format numbers (default is true)
        body.put("punctuate", true);
        body.put("format_text", true);
        body.put("speech_models", java.util.Arrays.asList("universal-3-pro", "universal-2"));

        HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(body, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "https://api.assemblyai.com/v2/transcript", 
                requestEntity, 
                Map.class
        );

        if ((response.getStatusCode() == HttpStatus.OK || response.getStatusCode() == HttpStatus.CREATED) 
                && response.getBody() != null) {
            return (String) response.getBody().get("id");
        } else {
            throw new RuntimeException("Failed to submit transcription request. Status: " + response.getStatusCode());
        }
    }

    private String pollForTranscript(String transcriptId, String apiKeyValue) {
        String url = "https://api.assemblyai.com/v2/transcript/" + transcriptId;
        HttpHeaders headers = new HttpHeaders();
        headers.set("authorization", apiKeyValue);
        HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

        int maxAttempts = 45; // 45 * 2s = 90 seconds max timeout
        int attempt = 0;

        while (attempt < maxAttempts) {
            try {
                Thread.sleep(2000); // Wait 2 seconds between polls
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Polling interrupted", e);
            }

            ResponseEntity<Map> response = restTemplate.exchange(
                    url, 
                    HttpMethod.GET, 
                    requestEntity, 
                    Map.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                String status = (String) response.getBody().get("status");
                logger.debug("AssemblyAI polling status: {}", status);

                if ("completed".equals(status)) {
                    return (String) response.getBody().get("text");
                } else if ("failed".equals(status)) {
                    String errorMsg = (String) response.getBody().get("error");
                    throw new RuntimeException("AssemblyAI transcription failed: " + errorMsg);
                }
            } else {
                throw new RuntimeException("Polling failed with status code: " + response.getStatusCode());
            }

            attempt++;
        }

        throw new RuntimeException("Transcription timed out. The file might be too large or the API server is busy.");
    }

    private String generateMockTranscript(String filename) {
        return "This is a simulated transcript. The backend is running in Mock Mode because no AssemblyAI API key was configured.\n\n" +
               "--- Mock Analysis ---\n" +
               "File Transcribed: " + filename + "\n" +
               "Date processed: " + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n\n" +
               "Transcript Content:\n" +
               "\"Hello and welcome! Thank you for testing out this Speech-to-Text application. This voice note has been successfully " +
               "uploaded to the Spring Boot backend, saved on the local disk inside the storage directory, and registered in our database. " +
               "Everything is working perfectly. To connect a live speech recognition provider, simply update your 'assemblyai.api.key' " +
               "and toggle 'speech.mock-mode=false' in application.properties. Have a great day!\"";
    }
}
