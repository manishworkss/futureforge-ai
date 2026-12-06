package com.futureforge.ai.repository;

import com.futureforge.ai.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT m FROM ChatMessage m WHERE m.chatSession.id = :sessionId ORDER BY m.createdAt ASC, m.id ASC")
    List<ChatMessage> findByChatSessionIdOrderByCreatedAtAsc(@Param("sessionId") Long sessionId);

    List<ChatMessage> findByUserIdAndChatSessionIsNullOrderByCreatedAtAsc(Long userId);

    @Transactional
    void deleteByUserId(Long userId);
}
