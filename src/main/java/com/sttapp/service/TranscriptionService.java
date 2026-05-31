package com.sttapp.service;

import com.sttapp.dto.TranscriptionResponse;
import com.sttapp.model.Transcription;
import com.sttapp.model.User;
import com.sttapp.repository.TranscriptionRepository;
import com.sttapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TranscriptionService {

    @Autowired
    private TranscriptionRepository transcriptionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AudioStorageService audioStorageService;

    @Autowired
    private SpeechToTextService speechToTextService;

    @Autowired
    private TranslationService translationService;

    @Transactional
    public TranscriptionResponse processTranscription(MultipartFile file, String email) {
        return processTranscription(file, email, null);
    }

    @Transactional
    public TranscriptionResponse processTranscription(MultipartFile file, String email, String customApiKey) {
        // 1. Fetch current user
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Authenticated user not found."));

        // 2. Store audio file locally
        String storedFileName = audioStorageService.storeFile(file);
        Path storedFilePath = audioStorageService.getFilePath(storedFileName);

        // 3. Perform transcription (AssemblyAI / Mock)
        String transcript = speechToTextService.transcribeAudio(storedFilePath, file.getOriginalFilename(), customApiKey);

        // 4. Save transcription in database
        Transcription transcription = new Transcription(user, storedFileName, transcript);
        Transcription saved = transcriptionRepository.save(transcription);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TranscriptionResponse> getHistoryForUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Authenticated user not found."));

        return transcriptionRepository.findByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TranscriptionResponse getTranscriptionDetails(Long id, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Authenticated user not found."));

        Transcription transcription = transcriptionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Transcription not found with ID: " + id));

        // Security check: ensure transcription belongs to the requesting user
        if (!transcription.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized access to transcription.");
        }

        return mapToResponse(transcription);
    }

    private TranscriptionResponse mapToResponse(Transcription transcription) {
        TranscriptionResponse response = new TranscriptionResponse(
                transcription.getId(),
                transcription.getAudioFile(),
                transcription.getTranscript(),
                transcription.getCreatedAt()
        );
        if (transcription.getTranslations() != null) {
            response.setTranslations(
                transcription.getTranslations().stream()
                    .map(translationService::mapToResponse)
                    .collect(Collectors.toList())
            );
        }
        return response;
    }
}
