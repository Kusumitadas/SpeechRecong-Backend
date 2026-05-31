package com.sttapp.repository;

import com.sttapp.model.Transcription;
import com.sttapp.model.Translation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TranslationRepository extends JpaRepository<Translation, Long> {
    List<Translation> findByTranscriptionOrderByCreatedAtDesc(Transcription transcription);
    Optional<Translation> findByTranscriptionAndLanguageCode(Transcription transcription, String languageCode);
}
