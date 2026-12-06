package com.futureforge.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.response.DomainRecommendationResponse;
import com.futureforge.ai.entity.DomainRecommendation;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.exception.UpstreamServiceException;
import com.futureforge.ai.repository.DomainRecommendationRepository;
import com.futureforge.ai.util.AiJsonParser;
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
    private final AiJsonParser aiJsonParser;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public DomainRecommendationResponse recommendDomain(User user) {
        String aiResponse = aiOrchestrationService.generateDomainRecommendations(user);
        DomainRecommendationResponse validated = parseAndNormalize(aiResponse);

        String normalizedJson;
        try {
            normalizedJson = objectMapper.writeValueAsString(validated);
        } catch (JsonProcessingException e) {
            throw new UpstreamServiceException("Failed to serialize normalized domain recommendations", e);
        }

        DomainRecommendation saved = transactionTemplate.execute(status -> {
            DomainRecommendation recommendation = DomainRecommendation.builder()
                    .user(user)
                    .aiResponseJson(normalizedJson)
                    .build();
            return domainRepository.save(recommendation);
        });

        validated.setId(saved.getId());
        return validated;
    }

    @Transactional(readOnly = true)
    public DomainRecommendationResponse getLatestRecommendation(User user) {
        DomainRecommendation recommendation = domainRepository.findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No domain recommendations found."));
        DomainRecommendationResponse response = parseAndNormalize(recommendation.getAiResponseJson());
        response.setId(recommendation.getId());
        return response;
    }

    private DomainRecommendationResponse parseAndNormalize(String rawJson) {
        DomainRecommendationResponse response = aiJsonParser.parseObject(
                rawJson,
                DomainRecommendationResponse.class,
                "domain recommendation"
        );
        if (response.getRecommendations() == null || response.getRecommendations().isEmpty()) {
            throw new UpstreamServiceException("AI service returned empty domain recommendations");
        }
        for (DomainRecommendationResponse.Domain domain : response.getRecommendations()) {
            if (domain.getDomainName() == null || domain.getDomainName().isBlank()) {
                throw new UpstreamServiceException("AI service returned a domain entry without a name");
            }
            if (domain.getMatchPercentage() == null) {
                domain.setMatchPercentage(50);
            } else {
                domain.setMatchPercentage(Math.max(0, Math.min(100, domain.getMatchPercentage())));
            }
        }
        return response;
    }
}
