package com.sttapp.controller;

import com.sttapp.dto.TranscriptionResponse;
import com.sttapp.service.AudioStorageService;
import com.sttapp.service.TranscriptionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/speech")
public class SpeechController {

    @Autowired
    private TranscriptionService transcriptionService;

    @Autowired
    private AudioStorageService audioStorageService;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadAudio(@RequestParam("file") MultipartFile file, 
                                         @RequestHeader(value = "X-AssemblyAI-Key", required = false) String customApiKey,
                                         Principal principal) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(createMessageResponse("File is empty. Please select a valid audio file."));
        }
        try {
            String email = principal.getName();
            TranscriptionResponse response = transcriptionService.processTranscription(file, email, customApiKey);
            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(createMessageResponse(ex.getMessage()));
        }
    }

    @PostMapping("/record")
    public ResponseEntity<?> uploadRecording(@RequestParam("file") MultipartFile file, 
                                            @RequestHeader(value = "X-AssemblyAI-Key", required = false) String customApiKey,
                                            Principal principal) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(createMessageResponse("Recording file is empty. Please try recording again."));
        }
        try {
            String email = principal.getName();
            // Process live audio recording (similar storage and parsing flow)
            TranscriptionResponse response = transcriptionService.processTranscription(file, email, customApiKey);
            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(createMessageResponse(ex.getMessage()));
        }
    }

    @GetMapping("/history")
    public ResponseEntity<?> getHistory(Principal principal) {
        try {
            String email = principal.getName();
            List<TranscriptionResponse> history = transcriptionService.getHistoryForUser(email);
            return ResponseEntity.ok(history);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(createMessageResponse(ex.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getTranscriptDetails(@PathVariable Long id, Principal principal) {
        try {
            String email = principal.getName();
            TranscriptionResponse response = transcriptionService.getTranscriptionDetails(id, email);
            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(createMessageResponse(ex.getMessage()));
        }
    }

    // Custom helper endpoint to fetch/stream the audio file for playing back in the frontend.
    @GetMapping("/audio/{fileName:.+}")
    public ResponseEntity<Resource> serveAudioFile(@PathVariable String fileName) {
        try {
            Resource resource = audioStorageService.loadFileAsResource(fileName);
            
            // Resolve content type based on extension
            String contentType = "application/octet-stream";
            if (fileName.endsWith(".mp3")) {
                contentType = "audio/mpeg";
            } else if (fileName.endsWith(".wav")) {
                contentType = "audio/wav";
            } else if (fileName.endsWith(".m4a")) {
                contentType = "audio/mp4";
            } else if (fileName.endsWith(".webm")) {
                contentType = "audio/webm";
            } else if (fileName.endsWith(".ogg")) {
                contentType = "audio/ogg";
            }

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                    .body(resource);
        } catch (Exception ex) {
            return ResponseEntity.notFound().build();
        }
    }

    private Map<String, String> createMessageResponse(String message) {
        Map<String, String> response = new HashMap<>();
        response.put("message", message);
        return response;
    }
}
