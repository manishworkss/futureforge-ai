package com.futureforge.ai.service;

import com.futureforge.ai.dto.request.ChatMessageRequest;
import com.futureforge.ai.dto.response.ChatMessageResponse;
import com.futureforge.ai.dto.response.ChatSessionResponse;
import com.futureforge.ai.entity.ChatMessage;
import com.futureforge.ai.entity.ChatSession;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.enums.MessageRole;
import com.futureforge.ai.exception.ForbiddenException;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.repository.ChatMessageRepository;
import com.futureforge.ai.repository.ChatSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final AiOrchestrationService aiOrchestrationService;
    private final TransactionTemplate transactionTemplate;

    public ChatMessageResponse sendMessage(User user, ChatMessageRequest request) {
        // Step 1: Short transaction to validate ownership, create session if new, and save user message
        Long sessionId = transactionTemplate.execute(status -> {
            ChatSession session;
            if (request.getSessionId() == null) {
                String content = request.getContent();
                String title = content.length() > 30 ? content.substring(0, 30) + "..." : content;
                session = chatSessionRepository.save(ChatSession.builder()
                        .user(user)
                        .title(title)
                        .build());
            } else {
                session = chatSessionRepository.findById(request.getSessionId())
                        .orElseThrow(() -> new ResourceNotFoundException("ChatSession", "id", request.getSessionId()));
                if (!session.getUser().getId().equals(user.getId())) {
                    throw new ForbiddenException("You do not have access to this chat session");
                }
            }

            ChatMessage userMsg = ChatMessage.builder()
                    .user(user)
                    .chatSession(session)
                    .role(MessageRole.USER)
                    .content(request.getContent())
                    .build();
            chatMessageRepository.save(userMsg);
            return session.getId();
        });

        // Step 2: Execute external AI HTTP call outside any database transaction
        String aiResponse = aiOrchestrationService.generateMentorChatResponse(user, sessionId);

        // Step 3: Short transaction to persist AI reply and advance session updatedAt
        return transactionTemplate.execute(status -> {
            ChatSession session = chatSessionRepository.findById(sessionId)
                    .orElseThrow(() -> new ResourceNotFoundException("ChatSession", "id", sessionId));

            ChatMessage aiMsg = ChatMessage.builder()
                    .user(user)
                    .chatSession(session)
                    .role(MessageRole.ASSISTANT)
                    .content(aiResponse)
                    .build();
            aiMsg = chatMessageRepository.save(aiMsg);

            session.setUpdatedAt(LocalDateTime.now());
            chatSessionRepository.save(session);

            return mapToResponse(aiMsg);
        });
    }

    @Transactional
    public List<ChatSessionResponse> getUserSessions(User user) {
        List<ChatMessage> legacyMessages = chatMessageRepository.findByUserIdAndChatSessionIsNullOrderByCreatedAtAsc(user.getId());
        if (!legacyMessages.isEmpty()) {
            ChatSession legacySession = ChatSession.builder()
                    .user(user)
                    .title("Legacy Chat")
                    .build();
            legacySession = chatSessionRepository.save(legacySession);
            for (ChatMessage msg : legacyMessages) {
                msg.setChatSession(legacySession);
                chatMessageRepository.save(msg);
            }
        }

        List<ChatSession> sessions = chatSessionRepository.findByUserIdOrderByUpdatedAtDesc(user.getId());
        return sessions.stream()
                .map(s -> ChatSessionResponse.builder()
                        .id(s.getId())
                        .title(s.getTitle())
                        .createdAt(s.getCreatedAt())
                        .updatedAt(s.getUpdatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getSessionMessages(User user, Long sessionId) {
        ChatSession session = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ChatSession", "id", sessionId));
        if (!session.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You do not have access to this chat session");
        }

        List<ChatMessage> messages = chatMessageRepository.findByChatSessionIdOrderByCreatedAtAsc(sessionId);
        return messages.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteSession(User user, Long sessionId) {
        ChatSession session = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ChatSession", "id", sessionId));
        if (!session.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You do not have access to this chat session");
        }
        chatSessionRepository.delete(session);
    }

    @Transactional
    public void clearChatHistory(User user) {
        chatMessageRepository.deleteByUserId(user.getId());
        List<ChatSession> sessions = chatSessionRepository.findByUserIdOrderByUpdatedAtDesc(user.getId());
        chatSessionRepository.deleteAll(sessions);
    }

    private ChatMessageResponse mapToResponse(ChatMessage msg) {
        return ChatMessageResponse.builder()
                .id(msg.getId())
                .sessionId(msg.getChatSession() != null ? msg.getChatSession().getId() : null)
                .role(msg.getRole())
                .content(msg.getContent())
                .createdAt(msg.getCreatedAt())
                .build();
    }
}
