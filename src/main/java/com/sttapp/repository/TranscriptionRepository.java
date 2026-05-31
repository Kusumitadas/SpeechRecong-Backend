package com.sttapp.repository;

import com.sttapp.model.Transcription;
import com.sttapp.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TranscriptionRepository extends JpaRepository<Transcription, Long> {
    List<Transcription> findByUserOrderByCreatedAtDesc(User user);
}
