package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.futureforge.ai.dto.request.CareerAnalysisRequest;
import com.futureforge.ai.dto.response.CareerAnalysisResponse;
import com.futureforge.ai.entity.CareerAnalysis;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.repository.CareerAnalysisRepository;
import com.futureforge.ai.util.AiJsonParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CareerAnalysisService {

    private final CareerAnalysisRepository analysisRepository;
    private final AiOrchestrationService aiOrchestrationService;
    private final AiJsonParser aiJsonParser;
    private final TransactionTemplate transactionTemplate;

    public CareerAnalysisResponse analyzeCareer(User user, CareerAnalysisRequest request) {
        String careerGoal = request.getCareerGoal();
        if (request.getAdditionalContext() != null && !request.getAdditionalContext().isEmpty()) {
            careerGoal += " | Additional Context: " + request.getAdditionalContext();
        }

        log.info("Running career analysis for user: {}", user.getEmail());
        String aiResponse = aiOrchestrationService.generateCareerAnalysis(user, careerGoal);

        JsonNode json = aiJsonParser.parseTree(aiResponse, "career analysis");

        CareerAnalysis analysis = CareerAnalysis.builder()
                .user(user)
                .analysisInput(careerGoal)
                .careerFitScore(getJsonText(json, "careerFitScore"))
                .analysisResult(getJsonText(json, "analysisResult"))
                .strengths(getJsonText(json, "strengths"))
                .weaknesses(getJsonText(json, "weaknesses"))
                .recommendations(getJsonText(json, "recommendations"))
                .build();

        CareerAnalysis saved = transactionTemplate.execute(status -> analysisRepository.save(analysis));
        log.info("Career analysis saved with id: {}", saved.getId());

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CareerAnalysisResponse> getUserAnalyses(User user) {
        return analysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CareerAnalysisResponse getAnalysisById(User user, Long analysisId) {
        CareerAnalysis analysis = analysisRepository.findById(analysisId)
                .orElseThrow(() -> new ResourceNotFoundException("Career Analysis", "id", analysisId));

        if (!analysis.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Career Analysis", "id", analysisId);
        }

        return mapToResponse(analysis);
    }

    @Transactional
    public void deleteAnalysis(User user, Long analysisId) {
        CareerAnalysis analysis = analysisRepository.findById(analysisId)
                .orElseThrow(() -> new ResourceNotFoundException("Career Analysis", "id", analysisId));

        if (!analysis.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Career Analysis", "id", analysisId);
        }

        analysisRepository.delete(analysis);
        log.info("Career analysis {} deleted for user: {}", analysisId, user.getEmail());
    }

    private String getJsonText(JsonNode json, String field) {
        JsonNode node = json.get(field);
        if (node == null || node.isNull()) return null;
        if (node.isArray()) return node.toString();
        return node.asText();
    }

    private CareerAnalysisResponse mapToResponse(CareerAnalysis analysis) {
        return CareerAnalysisResponse.builder()
                .id(analysis.getId())
                .analysisInput(analysis.getAnalysisInput())
                .analysisResult(analysis.getAnalysisResult())
                .careerFitScore(analysis.getCareerFitScore())
                .strengths(analysis.getStrengths())
                .weaknesses(analysis.getWeaknesses())
                .recommendations(analysis.getRecommendations())
                .createdAt(analysis.getCreatedAt())
                .build();
    }
}
