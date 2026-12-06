package com.futureforge.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.response.DomainRecommendationResponse;
import com.futureforge.ai.entity.DomainRecommendation;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.exception.UpstreamServiceException;
import com.futureforge.ai.repository.DomainRecommendationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
@Slf4j
public class DomainRecommendationService {

    private final DomainRecommendationRepository domainRepository;
    private final AiOrchestrationService aiOrchestrationService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public DomainRecommendationResponse recommendDomain(User user) {
        // Perform AI call outside any database transaction to avoid holding HikariCP connections
        String aiResponse = aiOrchestrationService.generateDomainRecommendations(user);

        DomainRecommendation saved = transactionTemplate.execute(status -> {
            DomainRecommendation recommendation = DomainRecommendation.builder()
                    .user(user)
                    .aiResponseJson(aiResponse)
                    .build();
            return domainRepository.save(recommendation);
        });

        return parseResponse(saved);
    }

    @Transactional(readOnly = true)
    public DomainRecommendationResponse getLatestRecommendation(User user) {
        DomainRecommendation recommendation = domainRepository.findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No domain recommendations found."));
        return parseResponse(recommendation);
    }

    private DomainRecommendationResponse parseResponse(DomainRecommendation recommendation) {
        try {
            DomainRecommendationResponse response = objectMapper.readValue(
                    recommendation.getAiResponseJson(),
                    DomainRecommendationResponse.class
            );
            response.setId(recommendation.getId());
            return response;
        } catch (JsonProcessingException e) {
            log.error("Failed to parse domain recommendation JSON (id={}): {}", recommendation.getId(), e.getMessage());
            throw new UpstreamServiceException("Failed to parse AI domain recommendations payload.", e);
        }
    }
}
