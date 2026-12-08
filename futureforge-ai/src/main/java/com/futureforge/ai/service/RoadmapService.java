package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.futureforge.ai.dto.request.RoadmapRequest;
import com.futureforge.ai.dto.response.RoadmapResponse;
import com.futureforge.ai.entity.Roadmap;
import com.futureforge.ai.entity.RoadmapMilestone;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.enums.DifficultyLevel;
import com.futureforge.ai.entity.enums.RoadmapStatus;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.exception.UpstreamServiceException;
import com.futureforge.ai.repository.RoadmapMilestoneRepository;
import com.futureforge.ai.repository.RoadmapRepository;
import com.futureforge.ai.util.AiJsonParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoadmapService {

    private final RoadmapRepository roadmapRepository;
    private final RoadmapMilestoneRepository milestoneRepository;
    private final AiOrchestrationService aiOrchestrationService;
    private final AiJsonParser aiJsonParser;
    private final TransactionTemplate transactionTemplate;

    public RoadmapResponse generateRoadmap(User user, RoadmapRequest request) {
        String preferences = "";
        if (request.getCurrentSkillLevel() != null) {
            preferences += "Current Skill Level: " + request.getCurrentSkillLevel() + "\n";
        }
        if (request.getDesiredWeeks() != null) {
            preferences += "Preferred Duration: " + request.getDesiredWeeks() + " weeks\n";
        }
        if (request.getAdditionalPreferences() != null) {
            preferences += request.getAdditionalPreferences();
        }

        log.info("Generating roadmap for user: {} targeting: {}", user.getEmail(), request.getTargetRole());
        String aiResponse = aiOrchestrationService.generateRoadmap(
                user, request.getTargetRole(), preferences, request.getAssessmentContext(), request.getDesiredWeeks());

        JsonNode json = aiJsonParser.parseTree(aiResponse, "roadmap");

        JsonNode milestonesNode = json.get("milestones");
        if (milestonesNode == null || !milestonesNode.isArray() || milestonesNode.isEmpty()) {
            throw new UpstreamServiceException("AI service returned a roadmap without milestones. Please retry.");
        }

        Roadmap roadmap = Roadmap.builder()
                .user(user)
                .targetRole(request.getTargetRole())
                .status(RoadmapStatus.ACTIVE)
                .title(getJsonText(json, "title", "Roadmap to " + request.getTargetRole()))
                .description(getJsonText(json, "description", ""))
                .build();

        String diffStr = getJsonText(json, "difficultyLevel", "INTERMEDIATE");
        try {
            roadmap.setDifficultyLevel(DifficultyLevel.valueOf(diffStr.toUpperCase()));
        } catch (Exception e) {
            roadmap.setDifficultyLevel(DifficultyLevel.INTERMEDIATE);
        }

        int defaultWeeks = request.getDesiredWeeks() != null ? request.getDesiredWeeks() : milestonesNode.size();
        int weeks = json.has("estimatedWeeks") ? json.get("estimatedWeeks").asInt(defaultWeeks) : defaultWeeks;
        if (weeks <= 0) {
            weeks = milestonesNode.size();
        }
        roadmap.setEstimatedWeeks(Math.min(weeks, 52));

        int order = 0;
        for (JsonNode m : milestonesNode) {
            int expectedWeek = order + 1;
            int rawWeek = m.has("weekNumber") ? m.get("weekNumber").asInt(expectedWeek) : expectedWeek;
            int normalizedWeek = rawWeek == expectedWeek ? rawWeek : expectedWeek;
            String title = getJsonText(m, "title", "Week " + expectedWeek);
            if (title.isBlank()) {
                title = "Phase " + expectedWeek;
            }
            RoadmapMilestone milestone = RoadmapMilestone.builder()
                    .weekNumber(normalizedWeek)
                    .title(title)
                    .description(getJsonText(m, "description", ""))
                    .resources(extractResourcesText(m.get("resources")))
                    .isCompleted(false)
                    .sortOrder(order)
                    .build();
            roadmap.addMilestone(milestone);
            order++;
        }

        Roadmap savedRoadmap = transactionTemplate.execute(status -> roadmapRepository.save(roadmap));
        log.info("Roadmap saved with id: {} and {} milestones", savedRoadmap.getId(), savedRoadmap.getMilestones().size());

        return mapToResponse(savedRoadmap);
    }

    @Transactional(readOnly = true)
    public List<RoadmapResponse> getUserRoadmaps(User user) {
        return roadmapRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public RoadmapResponse getRoadmapById(User user, Long roadmapId) {
        Roadmap roadmap = roadmapRepository.findWithMilestonesById(roadmapId)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap", "id", roadmapId));

        if (!roadmap.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Roadmap", "id", roadmapId);
        }

        return mapToResponse(roadmap);
    }

    @Transactional
    public RoadmapResponse toggleMilestone(User user, Long roadmapId, Long milestoneId) {
        Roadmap roadmap = roadmapRepository.findById(roadmapId)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap", "id", roadmapId));

        if (!roadmap.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Roadmap", "id", roadmapId);
        }

        RoadmapMilestone milestone = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new ResourceNotFoundException("Milestone", "id", milestoneId));

        if (!milestone.getRoadmap().getId().equals(roadmapId)) {
            throw new ResourceNotFoundException("Milestone", "id", milestoneId);
        }

        milestone.setIsCompleted(!Boolean.TRUE.equals(milestone.getIsCompleted()));
        milestoneRepository.save(milestone);

        boolean allCompleted = !roadmap.getMilestones().isEmpty()
                && roadmap.getMilestones().stream()
                        .allMatch(m -> Boolean.TRUE.equals(m.getIsCompleted()));
        RoadmapStatus targetStatus = allCompleted ? RoadmapStatus.COMPLETED : RoadmapStatus.ACTIVE;
        if (roadmap.getStatus() != RoadmapStatus.ARCHIVED && roadmap.getStatus() != targetStatus) {
            roadmap.setStatus(targetStatus);
            roadmapRepository.save(roadmap);
        }

        return mapToResponse(roadmap);
    }

    @Transactional
    public void deleteRoadmap(User user, Long roadmapId) {
        Roadmap roadmap = roadmapRepository.findById(roadmapId)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap", "id", roadmapId));

        if (!roadmap.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Roadmap", "id", roadmapId);
        }

        roadmapRepository.delete(roadmap);
        log.info("Roadmap {} deleted for user: {}", roadmapId, user.getEmail());
    }

    private String extractResourcesText(JsonNode resourcesNode) {
        if (resourcesNode == null || resourcesNode.isNull()) {
            return "";
        }
        if (resourcesNode.isArray()) {
            List<String> lines = new ArrayList<>();
            int idx = 1;
            for (JsonNode item : resourcesNode) {
                String text = item.asText("").trim();
                if (!text.isBlank()) {
                    lines.add(idx++ + ". " + text);
                }
            }
            return String.join("\n", lines);
        }
        return resourcesNode.asText("");
    }

    private String getJsonText(JsonNode json, String field, String defaultValue) {
        JsonNode node = json.get(field);
        if (node == null || node.isNull()) return defaultValue;
        return node.asText(defaultValue);
    }

    private RoadmapResponse mapToResponse(Roadmap roadmap) {
        return RoadmapResponse.builder()
                .id(roadmap.getId())
                .title(roadmap.getTitle())
                .targetRole(roadmap.getTargetRole())
                .difficultyLevel(roadmap.getDifficultyLevel())
                .estimatedWeeks(roadmap.getEstimatedWeeks())
                .description(roadmap.getDescription())
                .status(roadmap.getStatus())
                .milestones(roadmap.getMilestones().stream()
                        .map(m -> RoadmapResponse.MilestoneResponse.builder()
                                .id(m.getId())
                                .weekNumber(m.getWeekNumber())
                                .title(m.getTitle())
                                .description(m.getDescription())
                                .resources(m.getResources())
                                .isCompleted(m.getIsCompleted())
                                .sortOrder(m.getSortOrder())
                                .build())
                        .collect(Collectors.toList()))
                .createdAt(roadmap.getCreatedAt())
                .build();
    }
}
