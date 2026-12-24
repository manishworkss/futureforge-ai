package com.futureforge.ai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.futureforge.ai.config.JourneyPolicyProperties;
import com.futureforge.ai.entity.*;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.repository.*;
import com.futureforge.ai.util.JourneySecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class StudentJourneyService {

    private static final List<String> FINAL_TIERS = List.of("BEGINNER", "INTERMEDIATE", "ADVANCED");

    private final JourneyPolicyProperties policy;
    private final JourneyAiService journeyAiService;
    private final JourneyCertificatePdfService certificatePdfService;
    private final UserProfileRepository userProfileRepository;
    private final JourneyInitialAssessmentRepository initialAssessmentRepo;
    private final JourneyDomainOptionRepository domainOptionRepo;
    private final JourneySelectedDomainRepository selectedDomainRepo;
    private final JourneyRoadmapRepository roadmapRepo;
    private final JourneyRoadmapStepRepository stepRepo;
    private final JourneyStepAttemptRepository stepAttemptRepo;
    private final JourneyFinalExamRepository finalExamRepo;
    private final JourneyFinalExamAttemptRepository finalExamAttemptRepo;
    private final JourneyCertificateRepository certificateRepo;
    private final JourneySkillReportRepository skillReportRepo;
    private final JourneyStudentConsentRepository consentRepo;
    private final RecruiterProfileRepository recruiterProfileRepo;
    private final JourneyCandidateMatchRepository matchRepo;
    private final JourneyInterviewInvitationRepository invitationRepo;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    @Value("${jwt.secret}")
    private String signingSecret;

    // ---------------------------------------------------------
    // 1. STATUS & NAVIGATION STATE MACHINE (ALL 9 SECTIONS)
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getJourneyStatus(User user) {
        boolean profileDone = isProfileCalibrated(user);
        Optional<JourneyInitialAssessment> initOpt = initialAssessmentRepo.findByUserId(user.getId());
        boolean initSubmitted = initOpt.isPresent() && "SUBMITTED".equals(initOpt.get().getStatus());
        boolean initActive = initOpt.isPresent() && "IN_PROGRESS".equals(initOpt.get().getStatus());

        Optional<JourneySelectedDomain> selOpt = selectedDomainRepo.findByUserId(user.getId());
        Optional<JourneyRoadmap> rmOpt = roadmapRepo.findTopByUserIdOrderByCreatedAtDesc(user.getId());

        List<JourneyRoadmapStep> steps = rmOpt.map(rm -> stepRepo.findByRoadmapIdOrderByStepNumberAsc(rm.getId()))
                .orElse(List.of());
        long completedSteps = steps.stream().filter(s -> "COMPLETED".equals(s.getStatus())).count();
        boolean allStepsDone = !steps.isEmpty() && completedSteps == steps.size();
        boolean anyRevision = steps.stream().anyMatch(s -> "REVISION_REQUIRED".equals(s.getStatus()));
        boolean anyStepActiveExam = steps.stream().anyMatch(s -> s.getActiveQuestionsJson() != null && !s.getActiveQuestionsJson().isBlank());

        List<JourneyFinalExam> finals = rmOpt.map(rm -> finalExamRepo.findByUserIdAndRoadmapId(user.getId(), rm.getId()))
                .orElse(List.of());
        boolean allFinalsPassed = allStepsDone && finals.size() == 3 && finals.stream().allMatch(f -> Boolean.TRUE.equals(f.getPassed()));
        boolean anyFinalActiveExam = finals.stream().anyMatch(f -> f.getActiveQuestionsJson() != null && !f.getActiveQuestionsJson().isBlank());

        Optional<JourneyCertificate> certOpt = rmOpt.flatMap(rm -> certificateRepo.findByRoadmapId(rm.getId()));
        boolean certified = certOpt.isPresent();

        Map<String, String> states = new LinkedHashMap<>();
        states.put("profile", profileDone ? "COMPLETED" : "AVAILABLE");
        states.put("initialAssessment", !profileDone ? "LOCKED" : initSubmitted ? "COMPLETED" : initActive ? "IN_PROGRESS" : "AVAILABLE");
        states.put("domainSelection", !initSubmitted ? "LOCKED" : selOpt.isPresent() ? "COMPLETED" : "AVAILABLE");
        states.put("roadmap", rmOpt.isEmpty() ? "LOCKED" : allStepsDone ? "COMPLETED" : "IN_PROGRESS");
        states.put("learningWorkspace", rmOpt.isEmpty() ? "LOCKED" : allStepsDone ? "COMPLETED" : anyRevision ? "REVISION_REQUIRED" : "IN_PROGRESS");
        states.put("assessments", !initSubmitted ? "LOCKED" : (anyStepActiveExam || anyFinalActiveExam) ? "ASSESSMENT_PENDING" : allFinalsPassed ? "COMPLETED" : "AVAILABLE");
        states.put("finalCertification", !allStepsDone ? "LOCKED" : certified ? "CERTIFIED" : "AVAILABLE");
        states.put("skillReport", !certified ? "LOCKED" : "COMPLETED");
        states.put("careerOpportunities", !certified ? "LOCKED" : "AVAILABLE");

        int overallPct = 0;
        if (profileDone) overallPct += 10;
        if (initSubmitted) overallPct += 15;
        if (selOpt.isPresent()) overallPct += 10;
        if (!steps.isEmpty()) overallPct += (int) Math.round(45.0 * completedSteps / steps.size());
        if (allFinalsPassed || certified) overallPct += 20;

        String nextRoute = !profileDone ? "/profile"
                : !initSubmitted ? "/journey/initial-assessment"
                : selOpt.isEmpty() ? "/journey/domains"
                : !allStepsDone ? "/journey/learn"
                : !certified ? "/journey/final-certification"
                : "/journey/opportunities";

        String nextLabel = !profileDone ? "Complete Your Profile"
                : !initSubmitted ? "Take 30-Mark Initial Assessment"
                : selOpt.isEmpty() ? "Select Target Domain"
                : !allStepsDone ? "Continue Active Milestone"
                : !certified ? "Complete 3-Tier Final Certification"
                : "Review Career Opportunities";

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("profileCalibrated", profileDone);
        result.put("states", states);
        result.put("overallProgressPct", Math.min(100, overallPct));
        result.put("nextRoute", nextRoute);
        result.put("nextActionLabel", nextLabel);
        result.put("initialLevel", initOpt.map(JourneyInitialAssessment::getAssignedLevel).orElse(null));
        result.put("initialScore", initOpt.map(JourneyInitialAssessment::getTotalScore).orElse(null));
        result.put("selectedDomain", selOpt.map(JourneySelectedDomain::getDomainName).orElse(null));
        result.put("completedSteps", completedSteps);
        result.put("totalSteps", steps.size());
        result.put("certified", certified);
        result.put("certificateCode", certOpt.map(JourneyCertificate::getCertificateCode).orElse(null));
        result.put("activeExamInProgress", initActive || anyStepActiveExam || anyFinalActiveExam);
        result.put("policy", Map.of(
                "stepPassThreshold", policy.getStepPassThreshold(),
                "finalPassThreshold", policy.getFinalPassThreshold(),
                "finalBeginnerMaxAttempts", policy.getFinalBeginnerMaxAttempts(),
                "finalIntermediateMaxAttempts", policy.getFinalIntermediateMaxAttempts(),
                "finalAdvancedMaxAttempts", policy.getFinalAdvancedMaxAttempts()
        ));
        return result;
    }

    // ---------------------------------------------------------
    // 2. INITIAL 30-MARK BASELINE ASSESSMENT (ONE-TIME)
    // ---------------------------------------------------------

    public Map<String, Object> startInitialAssessment(User user) {
        requireCalibratedProfile(user);

        Optional<JourneyInitialAssessment> existing = initialAssessmentRepo.findByUserId(user.getId());
        if (existing.isPresent()) {
            JourneyInitialAssessment ia = existing.get();
            if ("SUBMITTED".equals(ia.getStatus())) {
                throw new BadRequestException("Initial baseline assessment can only be taken once.");
            }
            return buildInitialAssessmentDto(ia, false);
        }

        ArrayNode questions = journeyAiService.generateInitialAssessmentQuestions(user);
        try {
            JourneyInitialAssessment created = transactionTemplate.execute(status -> initialAssessmentRepo.save(
                    JourneyInitialAssessment.builder()
                            .user(user)
                            .status("IN_PROGRESS")
                            .maxScore(30)
                            .questionsJson(writeJson(questions))
                            .startedAt(LocalDateTime.now())
                            .build()
            ));
            return buildInitialAssessmentDto(created, false);
        } catch (DataIntegrityViolationException ex) {
            JourneyInitialAssessment raced = initialAssessmentRepo.findByUserId(user.getId())
                    .orElseThrow(() -> new BadRequestException("Initial assessment is already initialized."));
            if ("SUBMITTED".equals(raced.getStatus())) {
                throw new BadRequestException("Initial baseline assessment can only be taken once.");
            }
            return buildInitialAssessmentDto(raced, false);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getInitialAssessment(User user) {
        requireCalibratedProfile(user);
        JourneyInitialAssessment ia = initialAssessmentRepo.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Initial assessment has not been started yet."));
        return buildInitialAssessmentDto(ia, "SUBMITTED".equals(ia.getStatus()));
    }

    public Map<String, Object> submitInitialAssessment(User user, List<Integer> answers) {
        requireCalibratedProfile(user);
        JourneyInitialAssessment ia = initialAssessmentRepo.findByUserId(user.getId())
                .orElseThrow(() -> new BadRequestException("Start the initial assessment before submitting."));
        if ("SUBMITTED".equals(ia.getStatus())) {
            throw new BadRequestException("Initial assessment has already been submitted.");
        }

        ArrayNode questions = readArray(ia.getQuestionsJson());
        int totalScore = 0, beg = 0, inter = 0, adv = 0;
        List<String> strongTopics = new ArrayList<>();
        List<String> missedTopics = new ArrayList<>();

        for (int i = 0; i < questions.size(); i++) {
            JsonNode q = questions.get(i);
            int expected = q.path("correctIndex").asInt(0);
            int marks = q.path("marks").asInt(2);
            String level = q.path("level").asText("BEGINNER").toUpperCase(Locale.ROOT);
            String topic = q.path("topic").asText("Core Concept");
            int chosen = (answers != null && i < answers.size() && answers.get(i) != null) ? answers.get(i) : -1;

            if (chosen == expected) {
                totalScore += marks;
                if ("BEGINNER".equals(level)) beg += marks;
                else if ("INTERMEDIATE".equals(level)) inter += marks;
                else adv += marks;
                strongTopics.add(topic);
            } else {
                missedTopics.add(topic);
            }
        }

        String assignedLevel = totalScore <= policy.getInitialBeginnerMax() ? "BEGINNER"
                : totalScore <= policy.getInitialIntermediateMax() ? "INTERMEDIATE" : "ADVANCED";

        ObjectNode analysis = journeyAiService.analyzeInitialAssessment(
                user, totalScore, beg, inter, adv, assignedLevel,
                dedupe(missedTopics), dedupe(strongTopics)
        );

        int seconds = (int) Math.max(1, Duration.between(ia.getStartedAt(), LocalDateTime.now()).getSeconds());
        final int finalTotal = totalScore, finalBeg = beg, finalInter = inter, finalAdv = adv;
        JourneyInitialAssessment savedIa = transactionTemplate.execute(status -> {
            JourneyInitialAssessment locked = initialAssessmentRepo.findByUserIdForUpdate(user.getId())
                    .orElseThrow(() -> new BadRequestException("Start the initial assessment before submitting."));
            if ("SUBMITTED".equals(locked.getStatus())) {
                throw new BadRequestException("Initial assessment has already been submitted.");
            }
            locked.setStatus("SUBMITTED");
            locked.setTotalScore(finalTotal);
            locked.setBeginnerScore(finalBeg);
            locked.setIntermediateScore(finalInter);
            locked.setAdvancedScore(finalAdv);
            locked.setAssignedLevel(assignedLevel);
            locked.setAnswersJson(writeJson(answers != null ? answers : List.of()));
            locked.setAnalysisJson(writeJson(analysis));
            locked.setTimeTakenSeconds(seconds);
            locked.setSubmittedAt(LocalDateTime.now());
            return initialAssessmentRepo.save(locked);
        });

        return buildInitialAssessmentDto(savedIa, true);
    }

    // ---------------------------------------------------------
    // 3. AI DOMAIN RECOMMENDATIONS & CUSTOM DOMAIN SELECTION
    // ---------------------------------------------------------

    public List<JsonNode> recommendDomains(User user) {
        JourneyInitialAssessment ia = requireSubmittedInitial(user);
        ArrayNode recs = journeyAiService.recommendDomains(user, ia.getAnalysisJson());
        domainOptionRepo.save(JourneyDomainOption.builder()
                .user(user)
                .recommendationsJson(writeJson(recs))
                .build());
        List<JsonNode> out = new ArrayList<>();
        recs.forEach(out::add);
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDomainState(User user) {
        requireSubmittedInitial(user);
        Optional<JourneyDomainOption> opt = domainOptionRepo.findTopByUserIdOrderByCreatedAtDesc(user.getId());
        Optional<JourneySelectedDomain> sel = selectedDomainRepo.findByUserId(user.getId());
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("recommendations", opt.map(o -> readArray(o.getRecommendationsJson())).orElse(objectMapper.createArrayNode()));
        res.put("selectedDomain", sel.map(this::toSelectedDomainDto).orElse(null));
        return res;
    }

    public Map<String, Object> selectDomainAndGenerateRoadmap(User user, String domainName, boolean isCustom) {
        JourneyInitialAssessment ia = requireSubmittedInitial(user);
        if (domainName == null || domainName.isBlank()) {
            throw new BadRequestException("Domain name is required.");
        }
        // Protect existing student history from accidental overwrite once learning progress or certification exists
        Optional<JourneyRoadmap> existingRmOpt = roadmapRepo.findTopByUserIdOrderByCreatedAtDesc(user.getId());
        if (existingRmOpt.isPresent()) {
            JourneyRoadmap existingRm = existingRmOpt.get();
            List<JourneyRoadmapStep> existingSteps = stepRepo.findByRoadmapIdOrderByStepNumberAsc(existingRm.getId());
            boolean hasProgress = existingSteps.stream().anyMatch(s ->
                    "COMPLETED".equals(s.getStatus()) || (s.getAttemptsCount() != null && s.getAttemptsCount() > 0))
                    || certificateRepo.findByRoadmapId(existingRm.getId()).isPresent();
            if (hasProgress) {
                throw new BadRequestException(
                        "Your active roadmap already has saved progress or certification and cannot be overwritten. All completed steps and history are permanently preserved."
                );
            }
        }
        String trimmed = domainName.trim();

        JsonNode chosen = null;
        if (!isCustom) {
            Optional<JourneyDomainOption> opt = domainOptionRepo.findTopByUserIdOrderByCreatedAtDesc(user.getId());
            if (opt.isPresent()) {
                for (JsonNode n : readArray(opt.get().getRecommendationsJson())) {
                    if (n.path("domainName").asText("").equalsIgnoreCase(trimmed)) {
                        chosen = n;
                        break;
                    }
                }
            }
        }
        if (chosen == null) {
            chosen = journeyAiService.analyzeCustomDomain(user, trimmed, ia.getAnalysisJson());
            isCustom = true;
        }

        JourneySelectedDomain sd = selectedDomainRepo.findByUserId(user.getId())
                .orElse(JourneySelectedDomain.builder().user(user).build());
        sd.setDomainName(chosen.path("domainName").asText(trimmed));
        sd.setIsCustom(isCustom);
        sd.setDescription(chosen.path("description").asText(""));
        sd.setCompatibilityScore(chosen.path("compatibilityScore").asInt(65));
        sd.setCompatibilityExplanation(chosen.path("compatibilityExplanation").asText(""));
        sd.setRequiredSkillsJson(writeJson(chosen.path("requiredSkills")));
        sd.setMatchingSkillsJson(writeJson(chosen.path("matchingSkills")));
        sd.setMissingSkillsJson(writeJson(chosen.path("missingSkills")));
        sd.setCareerOpportunitiesJson(writeJson(chosen.path("careerOpportunities")));
        sd.setEstimatedDuration(chosen.path("estimatedDuration").asText("12 weeks"));
        sd.setRecommendedStartLevel(chosen.path("recommendedStartLevel").asText(ia.getAssignedLevel()));
        sd.setRecommendationReason(chosen.path("reason").asText(""));
        sd.setSelectedAt(LocalDateTime.now());
        selectedDomainRepo.save(sd);

        // Generate fresh personalized sequential roadmap
        String missingText = sd.getMissingSkillsJson() != null ? sd.getMissingSkillsJson() : "[]";
        ObjectNode rmJson = journeyAiService.generatePersonalizedRoadmap(
                user, sd.getDomainName(), ia.getAssignedLevel(), ia.getAnalysisJson(), missingText
        );

        JsonNode stepsNode = rmJson.get("steps");
        JourneyRoadmap roadmap = roadmapRepo.save(JourneyRoadmap.builder()
                .user(user)
                .domainName(sd.getDomainName())
                .currentLevel(ia.getAssignedLevel())
                .targetLevel(rmJson.path("targetLevel").asText("JOB_READY"))
                .totalSteps(stepsNode.size())
                .estimatedDuration(rmJson.path("estimatedDuration").asText("12 weeks"))
                .skillsToAcquireJson(writeJson(rmJson.path("skillsToAcquire")))
                .finalObjectivesJson(writeJson(rmJson.path("finalObjectives")))
                .status("ACTIVE")
                .build());

        int num = 1;
        for (JsonNode s : stepsNode) {
            stepRepo.save(JourneyRoadmapStep.builder()
                    .roadmap(roadmap)
                    .stepNumber(num)
                    .title(s.path("title").asText("Milestone " + num))
                    .objective(s.path("objective").asText(""))
                    .prerequisites(s.path("prerequisites").asText(""))
                    .expectedOutcomes(s.path("expectedOutcomes").asText(""))
                    .estimatedTime(s.path("estimatedTime").asText("2 weeks"))
                    .learningContentJson(writeJson(s.path("learningContent")))
                    .practiceJson(writeJson(s.path("practice")))
                    .resourcesJson(writeJson(s.path("resources")))
                    // Strict sequential unlocking: ONLY Step 1 starts unlocked
                    .status(num == 1 ? "AVAILABLE" : "LOCKED")
                    .bestScorePct(0)
                    .attemptsCount(0)
                    .build());
            num++;
        }

        // Pre-create locked 3-tier final exams
        for (String tier : FINAL_TIERS) {
            int maxTries = "BEGINNER".equals(tier) ? policy.getFinalBeginnerMaxAttempts()
                    : "INTERMEDIATE".equals(tier) ? policy.getFinalIntermediateMaxAttempts()
                    : policy.getFinalAdvancedMaxAttempts();
            finalExamRepo.save(JourneyFinalExam.builder()
                    .user(user)
                    .roadmap(roadmap)
                    .tier(tier)
                    .status("LOCKED")
                    .attemptsUsed(0)
                    .maxAttempts(maxTries)
                    .passThreshold(policy.getFinalPassThreshold())
                    .passed(false)
                    .bestScorePct(0)
                    .build());
        }

        return Map.of(
                "selectedDomain", toSelectedDomainDto(sd),
                "roadmap", buildRoadmapOverviewDto(roadmap)
        );
    }

    // ---------------------------------------------------------
    // 4. ROADMAP & STRICT SEQUENTIAL LOCKING
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getRoadmapOverview(User user) {
        JourneyRoadmap rm = requireActiveRoadmap(user);
        return buildRoadmapOverviewDto(rm);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getUnlockedStepDetail(User user, Long stepId) {
        JourneyRoadmapStep step = stepRepo.findByIdAndRoadmapUserId(stepId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap step not found."));
        // STRICT BACKEND AUTHORIZATION: never expose locked milestone material via URL or API
        if ("LOCKED".equals(step.getStatus())) {
            throw new AccessDeniedException("This milestone is locked. Complete the previous milestone at " + policy.getStepPassThreshold() + "% mastery first.");
        }
        return buildStepDetailDto(step);
    }

    @Transactional
    public Map<String, Object> markStepStarted(User user, Long stepId) {
        JourneyRoadmapStep step = stepRepo.findByIdAndRoadmapUserId(stepId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap step not found."));
        if ("LOCKED".equals(step.getStatus())) {
            throw new AccessDeniedException("This milestone is locked.");
        }
        if ("AVAILABLE".equals(step.getStatus())) {
            step.setStatus("IN_PROGRESS");
            stepRepo.save(step);
        }
        return buildStepDetailDto(step);
    }

    // ---------------------------------------------------------
    // 5. STEP-WISE MASTERY ASSESSMENT (95% + UNLIMITED UNIQUE RETRIES)
    // ---------------------------------------------------------

    public Map<String, Object> startStepAssessment(User user, Long stepId) {
        JourneyRoadmapStep step = stepRepo.findByIdAndRoadmapUserId(stepId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap step not found."));
        if ("LOCKED".equals(step.getStatus())) {
            throw new AccessDeniedException("Cannot start assessment for a locked milestone.");
        }

        if (step.getActiveQuestionsJson() != null && !step.getActiveQuestionsJson().isBlank()) {
            return Map.of(
                    "stepId", step.getId(),
                    "stepTitle", step.getTitle(),
                    "attemptNumber", step.getAttemptsCount() + 1,
                    "passThreshold", policy.getStepPassThreshold(),
                    "questions", stripAnswerKeys(readArray(step.getActiveQuestionsJson()))
            );
        }

        List<JourneyStepAttempt> past = stepAttemptRepo.findByRoadmapStepIdOrderByAttemptNumberDesc(step.getId());
        List<String> prevTexts = new ArrayList<>();
        for (JourneyStepAttempt a : past) {
            for (JsonNode q : readArray(a.getQuestionsJson())) {
                prevTexts.add(q.path("question").asText(""));
            }
        }

        int attemptNum = past.size() + 1;
        String diff = attemptNum == 1 ? "INTERMEDIATE" : attemptNum == 2 ? "UPPER_INTERMEDIATE" : "ADVANCED";
        String scope = step.getTitle() + " — " + step.getObjective()
                + (step.getPrerequisites() != null && !step.getPrerequisites().isBlank() ? " (Prerequisites: " + step.getPrerequisites() + ")" : "");

        ArrayNode questions = journeyAiService.generateUniqueAssessmentQuestions(
                step.getTitle(), step.getRoadmap().getDomainName(), diff, scope, 10, prevTexts
        );
        step.setActiveQuestionsJson(writeJson(questions));
        step.setActiveStartedAt(LocalDateTime.now());
        if ("AVAILABLE".equals(step.getStatus())) {
            step.setStatus("IN_PROGRESS");
        }
        stepRepo.save(step);

        return Map.of(
                "stepId", step.getId(),
                "stepTitle", step.getTitle(),
                "attemptNumber", attemptNum,
                "difficultyLevel", diff,
                "passThreshold", policy.getStepPassThreshold(),
                "questions", stripAnswerKeys(questions)
        );
    }

    public Map<String, Object> submitStepAssessment(User user, Long stepId, List<Integer> answers) {
        JourneyRoadmapStep step = stepRepo.findByIdAndRoadmapUserId(stepId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap step not found."));
        if ("LOCKED".equals(step.getStatus())) {
            throw new AccessDeniedException("Cannot submit assessment for a locked milestone.");
        }
        if (step.getActiveQuestionsJson() == null || step.getActiveQuestionsJson().isBlank()) {
            throw new BadRequestException("No active assessment found for this milestone.");
        }

        ArrayNode questions = readArray(step.getActiveQuestionsJson());
        int correct = 0;
        List<String> weakTopics = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            JsonNode q = questions.get(i);
            int expected = q.path("correctIndex").asInt(0);
            int chosen = (answers != null && i < answers.size() && answers.get(i) != null) ? answers.get(i) : -1;
            if (chosen == expected) correct++;
            else weakTopics.add(q.path("topic").asText(step.getTitle()));
        }

        int scorePct = questions.isEmpty() ? 0 : (int) Math.round(100.0 * correct / questions.size());
        boolean passed = scorePct >= policy.getStepPassThreshold();
        int attemptNum = step.getAttemptsCount() + 1;
        String diff = attemptNum == 1 ? "INTERMEDIATE" : attemptNum == 2 ? "UPPER_INTERMEDIATE" : "ADVANCED";
        int seconds = step.getActiveStartedAt() != null
                ? (int) Math.max(1, Duration.between(step.getActiveStartedAt(), LocalDateTime.now()).getSeconds())
                : 0;

        ObjectNode fb = journeyAiService.generateStepFeedback(
                step.getTitle(), scorePct, passed, policy.getStepPassThreshold(), dedupe(weakTopics)
        );

        final String submittedQuestionsJson = step.getActiveQuestionsJson();
        final int finalScorePct = scorePct;
        final boolean finalPassed = passed;
        final int finalSeconds = seconds;

        return transactionTemplate.execute(status -> {
            JourneyRoadmapStep lockedStep = stepRepo.findByIdAndRoadmapUserIdForUpdate(stepId, user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Roadmap step not found."));
            if (lockedStep.getActiveQuestionsJson() == null || lockedStep.getActiveQuestionsJson().isBlank()) {
                throw new BadRequestException("This assessment attempt has already been submitted.");
            }
            int nextAttemptNum = lockedStep.getAttemptsCount() + 1;
            String lockedDiff = nextAttemptNum == 1 ? "INTERMEDIATE" : nextAttemptNum == 2 ? "UPPER_INTERMEDIATE" : "ADVANCED";

            JourneyStepAttempt attempt = stepAttemptRepo.save(JourneyStepAttempt.builder()
                    .user(user)
                    .roadmapStep(lockedStep)
                    .attemptNumber(nextAttemptNum)
                    .difficultyLevel(lockedDiff)
                    .questionsJson(submittedQuestionsJson)
                    .answersJson(writeJson(answers != null ? answers : List.of()))
                    .scorePct(finalScorePct)
                    .passed(finalPassed)
                    .timeTakenSeconds(finalSeconds)
                    .weakAreasJson(writeJson(dedupe(weakTopics)))
                    .aiFeedback(fb.path("feedback").asText(""))
                    .revisionRecommendationsJson(writeJson(fb.path("revisionRecommendations")))
                    .submittedAt(LocalDateTime.now())
                    .build());

            boolean wasAlreadyCompleted = "COMPLETED".equals(lockedStep.getStatus());
            lockedStep.setAttemptsCount(nextAttemptNum);
            lockedStep.setBestScorePct(Math.max(lockedStep.getBestScorePct() != null ? lockedStep.getBestScorePct() : 0, finalScorePct));
            lockedStep.setActiveQuestionsJson(null);
            lockedStep.setActiveStartedAt(null);

            boolean unlockedNext = false;
            boolean allStepsCompleted = false;
            if (finalPassed) {
                lockedStep.setStatus("COMPLETED");
                if (lockedStep.getCompletedAt() == null) {
                    lockedStep.setCompletedAt(LocalDateTime.now());
                }
                stepRepo.save(lockedStep);

                Optional<JourneyRoadmapStep> nextOpt = stepRepo.findByRoadmapIdAndStepNumber(
                        lockedStep.getRoadmap().getId(), lockedStep.getStepNumber() + 1);
                if (nextOpt.isPresent()) {
                    JourneyRoadmapStep next = nextOpt.get();
                    if ("LOCKED".equals(next.getStatus())) {
                        next.setStatus("AVAILABLE");
                        stepRepo.save(next);
                        unlockedNext = true;
                    }
                } else {
                    // All roadmap steps done -> unlock Final Certification Exams
                    allStepsCompleted = true;
                    JourneyRoadmap rm = lockedStep.getRoadmap();
                    rm.setStatus("COMPLETED");
                    roadmapRepo.save(rm);
                    List<JourneyFinalExam> finals = finalExamRepo.findByUserIdAndRoadmapId(user.getId(), rm.getId());
                    for (JourneyFinalExam fe : finals) {
                        if ("LOCKED".equals(fe.getStatus())) {
                            fe.setStatus("AVAILABLE");
                            finalExamRepo.save(fe);
                        }
                    }
                }
            } else {
                // Never downgrade an already-COMPLETED milestone on a revision retry
                if (!wasAlreadyCompleted) {
                    lockedStep.setStatus("REVISION_REQUIRED");
                }
                stepRepo.save(lockedStep);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("attemptId", attempt.getId());
            result.put("attemptNumber", nextAttemptNum);
            result.put("scorePct", finalScorePct);
            result.put("passThreshold", policy.getStepPassThreshold());
            result.put("passed", finalPassed);
            result.put("unlockedNextStep", unlockedNext);
            result.put("allStepsCompleted", allStepsCompleted);
            result.put("weakAreas", dedupe(weakTopics));
            result.put("feedback", attempt.getAiFeedback());
            result.put("revisionRecommendations", readArray(attempt.getRevisionRecommendationsJson()));
            return result;
        });
    }

    // ---------------------------------------------------------
    // 6. FINAL 3-TIER CERTIFICATION EXAMS
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getFinalExams(User user) {
        JourneyRoadmap rm = requireActiveRoadmap(user);
        List<JourneyFinalExam> exams = finalExamRepo.findByUserIdAndRoadmapId(user.getId(), rm.getId());
        Map<String, JourneyFinalExam> byTier = new HashMap<>();
        exams.forEach(e -> byTier.put(e.getTier(), e));
        List<Map<String, Object>> out = new ArrayList<>();
        for (String tier : FINAL_TIERS) {
            JourneyFinalExam fe = byTier.get(tier);
            if (fe != null) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", fe.getId());
                row.put("tier", fe.getTier());
                row.put("status", fe.getStatus());
                row.put("attemptsUsed", fe.getAttemptsUsed());
                row.put("maxAttempts", fe.getMaxAttempts());
                row.put("passThreshold", fe.getPassThreshold());
                row.put("passed", fe.getPassed());
                row.put("bestScorePct", fe.getBestScorePct());
                row.put("passedAt", fe.getPassedAt());
                out.add(row);
            }
        }
        return out;
    }

    public Map<String, Object> startFinalExam(User user, String tier) {
        String normTier = normalizeTier(tier);
        JourneyRoadmap rm = requireActiveRoadmap(user);
        JourneyFinalExam fe = finalExamRepo.findByUserIdAndRoadmapIdAndTier(user.getId(), rm.getId(), normTier)
                .orElseThrow(() -> new ResourceNotFoundException("Final exam tier not found."));

        if ("LOCKED".equals(fe.getStatus())) {
            throw new AccessDeniedException("Complete all roadmap milestones to unlock Final Certification exams.");
        }
        if (Boolean.TRUE.equals(fe.getPassed())) {
            throw new BadRequestException("You have already passed the " + normTier + " certification exam.");
        }
        if (fe.getAttemptsUsed() >= fe.getMaxAttempts()) {
            throw new BadRequestException("Maximum attempts reached for the " + normTier + " certification exam.");
        }

        if (fe.getActiveQuestionsJson() != null && !fe.getActiveQuestionsJson().isBlank()) {
            return Map.of(
                    "tier", normTier,
                    "attemptNumber", fe.getAttemptsUsed() + 1,
                    "maxAttempts", fe.getMaxAttempts(),
                    "passThreshold", fe.getPassThreshold(),
                    "questions", stripAnswerKeys(readArray(fe.getActiveQuestionsJson()))
            );
        }

        List<JourneyFinalExamAttempt> past = finalExamAttemptRepo.findByFinalExamIdOrderByAttemptNumberDesc(fe.getId());
        List<String> prevTexts = new ArrayList<>();
        for (JourneyFinalExamAttempt a : past) {
            for (JsonNode q : readArray(a.getQuestionsJson())) {
                prevTexts.add(q.path("question").asText(""));
            }
        }

        String scope = rm.getDomainName() + " comprehensive " + normTier.toLowerCase(Locale.ROOT)
                + " certification covering: " + rm.getSkillsToAcquireJson();
        ArrayNode questions = journeyAiService.generateUniqueAssessmentQuestions(
                rm.getDomainName() + " " + normTier + " Final Exam",
                rm.getDomainName(), normTier, scope, 12, prevTexts
        );
        fe.setActiveQuestionsJson(writeJson(questions));
        fe.setActiveStartedAt(LocalDateTime.now());
        fe.setStatus("IN_PROGRESS");
        finalExamRepo.save(fe);

        return Map.of(
                "tier", normTier,
                "attemptNumber", fe.getAttemptsUsed() + 1,
                "maxAttempts", fe.getMaxAttempts(),
                "passThreshold", fe.getPassThreshold(),
                "questions", stripAnswerKeys(questions)
        );
    }

    public Map<String, Object> submitFinalExam(User user, String tier, List<Integer> answers) {
        String normTier = normalizeTier(tier);
        JourneyRoadmap rm = requireActiveRoadmap(user);
        JourneyFinalExam fe = finalExamRepo.findByUserIdAndRoadmapIdAndTier(user.getId(), rm.getId(), normTier)
                .orElseThrow(() -> new ResourceNotFoundException("Final exam tier not found."));

        if (fe.getActiveQuestionsJson() == null || fe.getActiveQuestionsJson().isBlank()) {
            throw new BadRequestException("Start the " + normTier + " certification exam first.");
        }

        ArrayNode questions = readArray(fe.getActiveQuestionsJson());
        int correct = 0;
        List<String> weakTopics = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            JsonNode q = questions.get(i);
            int expected = q.path("correctIndex").asInt(0);
            int chosen = (answers != null && i < answers.size() && answers.get(i) != null) ? answers.get(i) : -1;
            if (chosen == expected) correct++;
            else weakTopics.add(q.path("topic").asText(normTier));
        }

        int scorePct = questions.isEmpty() ? 0 : (int) Math.round(100.0 * correct / questions.size());
        boolean passed = scorePct >= fe.getPassThreshold();
        int attemptNum = fe.getAttemptsUsed() + 1;
        int seconds = fe.getActiveStartedAt() != null
                ? (int) Math.max(1, Duration.between(fe.getActiveStartedAt(), LocalDateTime.now()).getSeconds())
                : 0;

        ObjectNode fb = journeyAiService.generateStepFeedback(
                normTier + " Certification Exam", scorePct, passed, fe.getPassThreshold(), dedupe(weakTopics)
        );

        final String submittedQuestionsJson = fe.getActiveQuestionsJson();
        final int finalScorePct = scorePct;
        final boolean finalPassed = passed;
        final int finalSeconds = seconds;

        return transactionTemplate.execute(status -> {
            JourneyFinalExam lockedFe = finalExamRepo
                    .findByUserIdAndRoadmapIdAndTierForUpdate(user.getId(), rm.getId(), normTier)
                    .orElseThrow(() -> new ResourceNotFoundException("Final exam tier not found."));
            if (lockedFe.getActiveQuestionsJson() == null || lockedFe.getActiveQuestionsJson().isBlank()) {
                throw new BadRequestException("This final exam attempt has already been submitted.");
            }
            int nextAttemptNum = lockedFe.getAttemptsUsed() + 1;

            finalExamAttemptRepo.save(JourneyFinalExamAttempt.builder()
                    .finalExam(lockedFe)
                    .user(user)
                    .attemptNumber(nextAttemptNum)
                    .questionsJson(submittedQuestionsJson)
                    .answersJson(writeJson(answers != null ? answers : List.of()))
                    .scorePct(finalScorePct)
                    .passed(finalPassed)
                    .timeTakenSeconds(finalSeconds)
                    .weakAreasJson(writeJson(dedupe(weakTopics)))
                    .aiFeedback(fb.path("feedback").asText(""))
                    .submittedAt(LocalDateTime.now())
                    .build());

            lockedFe.setAttemptsUsed(nextAttemptNum);
            lockedFe.setBestScorePct(Math.max(lockedFe.getBestScorePct(), finalScorePct));
            lockedFe.setActiveQuestionsJson(null);
            lockedFe.setActiveStartedAt(null);
            if (finalPassed) {
                lockedFe.setPassed(true);
                lockedFe.setStatus("COMPLETED");
                if (lockedFe.getPassedAt() == null) {
                    lockedFe.setPassedAt(LocalDateTime.now());
                }
            } else if (!Boolean.TRUE.equals(lockedFe.getPassed())) {
                lockedFe.setStatus(nextAttemptNum >= lockedFe.getMaxAttempts() ? "EXHAUSTED" : "REVISION_REQUIRED");
            }
            finalExamRepo.save(lockedFe);

            List<JourneyFinalExam> allExams = finalExamRepo.findByUserIdAndRoadmapId(user.getId(), rm.getId());
            boolean allPassed = allExams.size() == 3 && allExams.stream().allMatch(e -> Boolean.TRUE.equals(e.getPassed()));

            String certificateCode = null;
            if (allPassed) {
                JourneyCertificate cert = issueCertificateAndReport(user, rm, allExams);
                certificateCode = cert.getCertificateCode();
                syncHrMatchesIfConsented(user, cert);
            }

            return Map.of(
                    "tier", normTier,
                    "scorePct", finalScorePct,
                    "passThreshold", lockedFe.getPassThreshold(),
                    "passed", finalPassed,
                    "attemptsUsed", nextAttemptNum,
                    "maxAttempts", lockedFe.getMaxAttempts(),
                    "weakAreas", dedupe(weakTopics),
                    "feedback", fb.path("feedback").asText(""),
                    "allFinalsPassed", allPassed,
                    "certificateCode", certificateCode != null ? certificateCode : ""
            );
        });
    }

    // ---------------------------------------------------------
    // 7. CERTIFICATE, VERIFICATION & AI SKILL REPORT
    // ---------------------------------------------------------

    private JourneyCertificate issueCertificateAndReport(User user, JourneyRoadmap rm, List<JourneyFinalExam> exams) {
        Optional<JourneyCertificate> existing = certificateRepo.findByRoadmapId(rm.getId());
        if (existing.isPresent()) return existing.get();

        String code = JourneySecurityUtils.generateCertificateCode(LocalDate.now().getYear());
        String verifyUrl = policy.getPublicVerifyBaseUrl().replaceAll("/+$", "") + "/verify/" + code;
        double avgFinal = exams.stream().mapToInt(JourneyFinalExam::getBestScorePct).average().orElse(0);
        String level = avgFinal >= 95 ? "Distinction" : avgFinal >= 88 ? "Advanced" : "Certified";
        LocalDateTime now = LocalDateTime.now();

        String sigPayload = code + "|" + user.getEmail() + "|" + rm.getDomainName() + "|" + level + "|" + now.toLocalDate();
        String sig = JourneySecurityUtils.hmacSha256Hex(sigPayload, signingSecret);

        JourneyCertificate cert = certificateRepo.save(JourneyCertificate.builder()
                .user(user)
                .roadmap(rm)
                .certificateCode(code)
                .studentName(user.getFullName())
                .domainName(rm.getDomainName())
                .certificationTitle("Certified " + rm.getDomainName() + " Specialist")
                .achievementLevel(level)
                .competenciesJson(rm.getSkillsToAcquireJson() != null ? rm.getSkillsToAcquireJson() : "[]")
                .verificationUrl(verifyUrl)
                .signatureHash(sig)
                .issuedAt(now)
                .build());

        // Build factual Skill & Performance Report from REAL DB rows
        JourneyInitialAssessment ia = initialAssessmentRepo.findByUserId(user.getId()).orElse(null);
        List<JourneyRoadmapStep> steps = stepRepo.findByRoadmapIdOrderByStepNumberAsc(rm.getId());
        List<JourneyStepAttempt> stepAttempts = stepAttemptRepo.findByUserIdOrderBySubmittedAtDesc(user.getId());

        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("studentName", user.getFullName());
        facts.put("domain", rm.getDomainName());
        facts.put("initialLevel", ia != null ? ia.getAssignedLevel() : "N/A");
        facts.put("initialScore", ia != null ? ia.getTotalScore() + "/30" : "N/A");
        facts.put("finalLevel", level);
        facts.put("completedMilestones", steps.size());
        facts.put("totalStepAttempts", stepAttempts.size());
        facts.put("averageStepScorePct", Math.round(steps.stream().mapToInt(s -> s.getBestScorePct() != null ? s.getBestScorePct() : 0).average().orElse(0)));
        Map<String, Integer> finalScores = new LinkedHashMap<>();
        exams.forEach(e -> finalScores.put(e.getTier(), e.getBestScorePct()));
        facts.put("finalExamScores", finalScores);
        facts.put("verifiedSkills", readArray(cert.getCompetenciesJson()));
        facts.put("certificateCode", cert.getCertificateCode());
        facts.put("verificationUrl", cert.getVerificationUrl());

        String narrativeJson = "{}";
        try {
            narrativeJson = journeyAiService.generateSkillReportNarrative(writeJson(facts));
        } catch (Exception e) {
            log.warn("Skill report AI narrative skipped: {}", e.getMessage());
        }
        facts.put("aiNarrative", readObject(narrativeJson));

        skillReportRepo.save(JourneySkillReport.builder()
                .user(user)
                .roadmap(rm)
                .certificate(cert)
                .reportJson(writeJson(facts))
                .createdAt(now)
                .build());

        return cert;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCertificate(User user) {
        JourneyCertificate cert = certificateRepo.findTopByUserIdOrderByIssuedAtDesc(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not issued yet. Pass all 3 final exams first."));
        return toCertificateDto(cert);
    }

    @Transactional(readOnly = true)
    public byte[] getCertificatePdf(User user) {
        JourneyCertificate cert = certificateRepo.findTopByUserIdOrderByIssuedAtDesc(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not issued yet."));
        return certificatePdfService.renderCertificatePdf(cert);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> verifyCertificatePublic(String certificateCode) {
        JourneyCertificate cert = certificateRepo.findByCertificateCode(certificateCode.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found."));
        Map<String, Object> dto = toCertificateDto(cert);
        dto.put("verified", true);
        return dto;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSkillReport(User user) {
        JourneySkillReport report = skillReportRepo.findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill report unlocks after certification."));
        return readObjectAsMap(report.getReportJson());
    }

    // ---------------------------------------------------------
    // 8. UNIFIED ASSESSMENT HISTORY
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getAssessmentHistory(User user) {
        Map<String, Object> res = new LinkedHashMap<>();
        initialAssessmentRepo.findByUserId(user.getId())
                .ifPresent(ia -> res.put("initialAssessment", buildInitialAssessmentDto(ia, "SUBMITTED".equals(ia.getStatus()))));

        List<Map<String, Object>> stepHistory = new ArrayList<>();
        for (JourneyStepAttempt a : stepAttemptRepo.findByUserIdOrderBySubmittedAtDesc(user.getId())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("stepId", a.getRoadmapStep().getId());
            m.put("stepTitle", a.getRoadmapStep().getTitle());
            m.put("attemptNumber", a.getAttemptNumber());
            m.put("difficultyLevel", a.getDifficultyLevel());
            m.put("scorePct", a.getScorePct());
            m.put("passed", a.getPassed());
            m.put("timeTakenSeconds", a.getTimeTakenSeconds());
            m.put("weakAreas", readArray(a.getWeakAreasJson()));
            m.put("aiFeedback", a.getAiFeedback());
            m.put("questions", readArray(a.getQuestionsJson()));
            m.put("submittedAnswers", readArray(a.getAnswersJson()));
            m.put("submittedAt", a.getSubmittedAt());
            stepHistory.add(m);
        }
        res.put("stepAttempts", stepHistory);

        List<Map<String, Object>> finalHistory = new ArrayList<>();
        for (JourneyFinalExamAttempt a : finalExamAttemptRepo.findByUserIdOrderBySubmittedAtDesc(user.getId())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("tier", a.getFinalExam().getTier());
            m.put("attemptNumber", a.getAttemptNumber());
            m.put("scorePct", a.getScorePct());
            m.put("passed", a.getPassed());
            m.put("timeTakenSeconds", a.getTimeTakenSeconds());
            m.put("weakAreas", readArray(a.getWeakAreasJson()));
            m.put("aiFeedback", a.getAiFeedback());
            m.put("questions", readArray(a.getQuestionsJson()));
            m.put("submittedAnswers", readArray(a.getAnswersJson()));
            m.put("submittedAt", a.getSubmittedAt());
            finalHistory.add(m);
        }
        res.put("finalAttempts", finalHistory);
        return res;
    }

    // ---------------------------------------------------------
    // 9. CONSENT-BASED HR PARTNER MATCHING & OPPORTUNITIES
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getConsent(User user) {
        JourneyStudentConsent c = consentRepo.findByUserId(user.getId()).orElse(null);
        return Map.of(
                "shareWithHr", c != null && Boolean.TRUE.equals(c.getShareWithHr()),
                "consentedAt", c != null && c.getConsentedAt() != null ? c.getConsentedAt().toString() : ""
        );
    }

    @Transactional
    public Map<String, Object> updateConsent(User user, boolean shareWithHr) {
        JourneyStudentConsent c = consentRepo.findByUserId(user.getId())
                .orElse(JourneyStudentConsent.builder().user(user).build());
        c.setShareWithHr(shareWithHr);
        if (shareWithHr && c.getConsentedAt() == null) {
            c.setConsentedAt(LocalDateTime.now());
        }
        consentRepo.save(c);

        if (shareWithHr) {
            certificateRepo.findTopByUserIdOrderByIssuedAtDesc(user.getId())
                    .ifPresent(cert -> syncHrMatchesIfConsented(user, cert));
        }
        return getConsent(user);
    }

    @Transactional
    public void syncHrMatchesIfConsented(User user, JourneyCertificate cert) {
        boolean consented = consentRepo.findByUserId(user.getId())
                .map(c -> Boolean.TRUE.equals(c.getShareWithHr()))
                .orElse(false);
        if (!consented) return;

        for (RecruiterProfile rp : recruiterProfileRepo.findAll()) {
            upsertCandidateMatch(user, rp, cert);
        }
    }

    /**
     * Synchronizes matches for a recruiter profile update across already-consented certified students,
     * ensuring newly registered recruiters immediately see opted-in talent without exposing private records.
     */
    @Transactional
    public void syncMatchesForRecruiter(RecruiterProfile rp) {
        if (rp == null || rp.getId() == null) return;
        for (JourneyStudentConsent consent : consentRepo.findByShareWithHrTrue()) {
            User student = consent.getUser();
            if (student == null || student.getId() == null) continue;
            certificateRepo.findTopByUserIdOrderByIssuedAtDesc(student.getId())
                    .ifPresent(cert -> upsertCandidateMatch(student, rp, cert));
        }
    }

    private void upsertCandidateMatch(User student, RecruiterProfile rp, JourneyCertificate cert) {
        Set<String> studentSkills = JourneySecurityUtils.tokenize(
                cert.getDomainName() + " " + cert.getCompetenciesJson());
        Set<String> recruiterTokens = JourneySecurityUtils.tokenize(
                rp.getHiringDomains() + " " + rp.getCompanyName());
        Set<String> overlap = new HashSet<>(studentSkills);
        overlap.retainAll(recruiterTokens);
        int score = recruiterTokens.isEmpty() ? 50
                : Math.min(100, Math.max(40, (int) Math.round(100.0 * overlap.size() / Math.max(1, Math.min(5, recruiterTokens.size())))));

        JourneyCandidateMatch match = matchRepo.findByStudentIdAndRecruiterId(student.getId(), rp.getId())
                .orElse(JourneyCandidateMatch.builder()
                        .student(student)
                        .recruiter(rp)
                        .certificate(cert)
                        .status("MATCHED")
                        .build());
        match.setCertificate(cert);
        match.setMatchScore(score);
        match.setMatchedSkillsJson(writeJson(overlap));
        matchRepo.save(match);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCareerOpportunities(User user) {
        Map<String, Object> consent = getConsent(user);
        List<Map<String, Object>> matches = new ArrayList<>();
        for (JourneyCandidateMatch m : matchRepo.findByStudentIdOrderByMatchScoreDesc(user.getId())) {
            matches.add(Map.of(
                    "matchId", m.getId(),
                    "companyName", m.getRecruiter().getCompanyName(),
                    "location", m.getRecruiter().getLocation(),
                    "hiringDomains", m.getRecruiter().getHiringDomains(),
                    "matchScore", m.getMatchScore(),
                    "status", m.getStatus()
            ));
        }

        List<Map<String, Object>> invitations = new ArrayList<>();
        for (JourneyInterviewInvitation inv : invitationRepo.findByStudentIdOrderByCreatedAtDesc(user.getId())) {
            invitations.add(Map.of(
                    "id", inv.getId(),
                    "companyName", inv.getRecruiter().getCompanyName(),
                    "roleTitle", inv.getRoleTitle(),
                    "scheduledAt", inv.getScheduledAt(),
                    "interviewMode", inv.getInterviewMode(),
                    "message", inv.getMessage() != null ? inv.getMessage() : "",
                    "status", inv.getStatus(),
                    "createdAt", inv.getCreatedAt()
            ));
        }

        return Map.of(
                "consent", consent,
                "matchedPartners", matches,
                "invitations", invitations
        );
    }

    // ---------------------------------------------------------
    // 10. CONTEXT PROVIDER FOR FUTUREFORGE AI MENTOR
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public String buildMentorJourneyContext(User user) {
        if (user == null) return "";
        StringBuilder sb = new StringBuilder();
        initialAssessmentRepo.findByUserId(user.getId()).ifPresent(ia -> {
            if ("IN_PROGRESS".equals(ia.getStatus())) {
                sb.append("ACTIVE_EXAM_ALERT: Student is currently taking the Initial 30-Mark Baseline Assessment. DO NOT reveal exam answers or solve assessment questions.\n");
            } else if ("SUBMITTED".equals(ia.getStatus())) {
                sb.append("Initial Assessment: ").append(ia.getTotalScore()).append("/30 (Level: ").append(ia.getAssignedLevel()).append(")\n");
            }
        });
        selectedDomainRepo.findByUserId(user.getId()).ifPresent(sd ->
                sb.append("Selected Domain: ").append(sd.getDomainName()).append("\n"));
        roadmapRepo.findTopByUserIdOrderByCreatedAtDesc(user.getId()).ifPresent(rm -> {
            List<JourneyRoadmapStep> steps = stepRepo.findByRoadmapIdOrderByStepNumberAsc(rm.getId());
            long done = steps.stream().filter(s -> "COMPLETED".equals(s.getStatus())).count();
            sb.append("Journey Progress: ").append(done).append("/").append(steps.size()).append(" milestones completed\n");
            steps.stream().filter(s -> !"COMPLETED".equals(s.getStatus()) && !"LOCKED".equals(s.getStatus())).findFirst()
                    .ifPresent(active -> {
                        sb.append("Active Milestone: Step ").append(active.getStepNumber()).append(" - ").append(active.getTitle())
                                .append(" (Status: ").append(active.getStatus()).append(")\n");
                        if (active.getActiveQuestionsJson() != null && !active.getActiveQuestionsJson().isBlank()) {
                            sb.append("ACTIVE_EXAM_ALERT: Student has an active milestone mastery assessment open. DO NOT give answers to assessment questions.\n");
                        }
                    });
            boolean activeFinal = finalExamRepo.findByUserIdAndRoadmapId(user.getId(), rm.getId()).stream()
                    .anyMatch(f -> f.getActiveQuestionsJson() != null && !f.getActiveQuestionsJson().isBlank());
            if (activeFinal) {
                sb.append("ACTIVE_EXAM_ALERT: Student currently has an active Final Certification exam open. DO NOT give answers to assessment questions.\n");
            }
            certificateRepo.findByRoadmapId(rm.getId()).ifPresent(cert ->
                    sb.append("Certification Earned: ").append(cert.getCertificationTitle())
                            .append(" (Level: ").append(cert.getAchievementLevel())
                            .append(", Code: ").append(cert.getCertificateCode()).append(")\n"));
        });
        return sb.toString();
    }

    // ---------------------------------------------------------
    // HELPERS
    // ---------------------------------------------------------

    private boolean isProfileCalibrated(User user) {
        return userProfileRepository.findByUserId(user.getId()).map(p ->
                notBlank(p.getEducation()) && notBlank(p.getCareerGoal())
                        && readArray(p.getSkillsJson()).size() > 0
                        && readArray(p.getInterestsJson()).size() > 0
        ).orElse(false);
    }

    private void requireCalibratedProfile(User user) {
        if (!isProfileCalibrated(user)) {
            throw new BadRequestException("Complete your profile (education, skills, interests, and career goal) first.");
        }
    }

    private JourneyInitialAssessment requireSubmittedInitial(User user) {
        JourneyInitialAssessment ia = initialAssessmentRepo.findByUserId(user.getId())
                .orElseThrow(() -> new AccessDeniedException("Complete the Initial 30-Mark Assessment first."));
        if (!"SUBMITTED".equals(ia.getStatus())) {
            throw new AccessDeniedException("Submit the Initial 30-Mark Assessment to unlock Domain Selection.");
        }
        return ia;
    }

    private JourneyRoadmap requireActiveRoadmap(User user) {
        return roadmapRepo.findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Select a career domain to generate your personalized roadmap."));
    }

    private Map<String, Object> buildInitialAssessmentDto(JourneyInitialAssessment ia, boolean includeAnalysis) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", ia.getId());
        dto.put("status", ia.getStatus());
        dto.put("totalScore", ia.getTotalScore());
        dto.put("maxScore", ia.getMaxScore());
        dto.put("beginnerScore", ia.getBeginnerScore());
        dto.put("intermediateScore", ia.getIntermediateScore());
        dto.put("advancedScore", ia.getAdvancedScore());
        dto.put("assignedLevel", ia.getAssignedLevel());
        dto.put("timeTakenSeconds", ia.getTimeTakenSeconds());
        dto.put("startedAt", ia.getStartedAt());
        dto.put("submittedAt", ia.getSubmittedAt());
        ArrayNode rawQ = readArray(ia.getQuestionsJson());
        dto.put("questions", includeAnalysis ? rawQ : stripAnswerKeys(rawQ));
        if (includeAnalysis) {
            dto.put("analysis", readObject(ia.getAnalysisJson()));
            dto.put("submittedAnswers", readArray(ia.getAnswersJson()));
        }
        return dto;
    }

    private Map<String, Object> toSelectedDomainDto(JourneySelectedDomain sd) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("domainName", sd.getDomainName());
        m.put("isCustom", sd.getIsCustom());
        m.put("description", sd.getDescription());
        m.put("compatibilityScore", sd.getCompatibilityScore());
        m.put("compatibilityExplanation", sd.getCompatibilityExplanation());
        m.put("requiredSkills", readArray(sd.getRequiredSkillsJson()));
        m.put("matchingSkills", readArray(sd.getMatchingSkillsJson()));
        m.put("missingSkills", readArray(sd.getMissingSkillsJson()));
        m.put("careerOpportunities", readArray(sd.getCareerOpportunitiesJson()));
        m.put("estimatedDuration", sd.getEstimatedDuration());
        m.put("recommendedStartLevel", sd.getRecommendedStartLevel());
        m.put("reason", sd.getRecommendationReason());
        return m;
    }

    private Map<String, Object> buildRoadmapOverviewDto(JourneyRoadmap rm) {
        List<JourneyRoadmapStep> steps = stepRepo.findByRoadmapIdOrderByStepNumberAsc(rm.getId());
        long completed = steps.stream().filter(s -> "COMPLETED".equals(s.getStatus())).count();
        List<Map<String, Object>> summaries = new ArrayList<>();
        for (JourneyRoadmapStep s : steps) {
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("id", s.getId());
            sm.put("stepNumber", s.getStepNumber());
            sm.put("title", s.getTitle());
            sm.put("objective", s.getObjective());
            sm.put("status", s.getStatus());
            sm.put("estimatedTime", s.getEstimatedTime());
            sm.put("bestScorePct", s.getBestScorePct());
            sm.put("attemptsCount", s.getAttemptsCount());
            sm.put("unlockRequirement", s.getStepNumber() == 1
                    ? "Available after roadmap generation"
                    : "Pass Step " + (s.getStepNumber() - 1) + " at " + policy.getStepPassThreshold() + "%+");
            // LOCKED steps NEVER expose learningContent, practice, or resources here!
            summaries.add(sm);
        }

        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", rm.getId());
        dto.put("domainName", rm.getDomainName());
        dto.put("currentLevel", rm.getCurrentLevel());
        dto.put("targetLevel", rm.getTargetLevel());
        dto.put("totalSteps", steps.size());
        dto.put("completedSteps", completed);
        dto.put("progressPct", steps.isEmpty() ? 0 : (int) Math.round(100.0 * completed / steps.size()));
        dto.put("estimatedDuration", rm.getEstimatedDuration());
        dto.put("skillsToAcquire", readArray(rm.getSkillsToAcquireJson()));
        dto.put("finalObjectives", readArray(rm.getFinalObjectivesJson()));
        dto.put("status", rm.getStatus());
        dto.put("steps", summaries);
        dto.put("stepPassThreshold", policy.getStepPassThreshold());
        return dto;
    }

    private Map<String, Object> buildStepDetailDto(JourneyRoadmapStep s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("stepNumber", s.getStepNumber());
        m.put("title", s.getTitle());
        m.put("objective", s.getObjective());
        m.put("prerequisites", s.getPrerequisites());
        m.put("expectedOutcomes", s.getExpectedOutcomes());
        m.put("estimatedTime", s.getEstimatedTime());
        m.put("status", s.getStatus());
        m.put("bestScorePct", s.getBestScorePct());
        m.put("attemptsCount", s.getAttemptsCount());
        m.put("passThreshold", policy.getStepPassThreshold());
        m.put("learningContent", readObject(s.getLearningContentJson()));
        m.put("practice", readObject(s.getPracticeJson()));
        m.put("resources", readArray(s.getResourcesJson()));
        m.put("hasActiveAssessment", s.getActiveQuestionsJson() != null && !s.getActiveQuestionsJson().isBlank());
        return m;
    }

    private Map<String, Object> toCertificateDto(JourneyCertificate c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("certificateCode", c.getCertificateCode());
        m.put("studentName", c.getStudentName());
        m.put("domainName", c.getDomainName());
        m.put("certificationTitle", c.getCertificationTitle());
        m.put("achievementLevel", c.getAchievementLevel());
        m.put("competencies", readArray(c.getCompetenciesJson()));
        m.put("verificationUrl", c.getVerificationUrl());
        m.put("signatureHash", c.getSignatureHash());
        m.put("issuedAt", c.getIssuedAt());
        return m;
    }

    private ArrayNode stripAnswerKeys(ArrayNode questions) {
        ArrayNode stripped = objectMapper.createArrayNode();
        for (JsonNode q : questions) {
            if (q instanceof ObjectNode obj) {
                ObjectNode copy = obj.deepCopy();
                copy.remove("correctIndex");
                copy.remove("explanation");
                stripped.add(copy);
            }
        }
        return stripped;
    }

    private String normalizeTier(String tier) {
        String norm = tier != null ? tier.trim().toUpperCase(Locale.ROOT) : "";
        if (!FINAL_TIERS.contains(norm)) {
            throw new BadRequestException("Tier must be BEGINNER, INTERMEDIATE, or ADVANCED.");
        }
        return norm;
    }

    private List<String> dedupe(List<String> items) {
        return new ArrayList<>(new LinkedHashSet<>(items));
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj != null ? obj : List.of());
        } catch (Exception e) {
            return "[]";
        }
    }

    private ArrayNode readArray(String json) {
        if (json == null || json.isBlank()) return objectMapper.createArrayNode();
        try {
            JsonNode n = objectMapper.readTree(json);
            return n.isArray() ? (ArrayNode) n : objectMapper.createArrayNode();
        } catch (Exception e) {
            return objectMapper.createArrayNode();
        }
    }

    private JsonNode readObject(String json) {
        if (json == null || json.isBlank()) return objectMapper.createObjectNode();
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return objectMapper.createObjectNode();
        }
    }

    private Map<String, Object> readObjectAsMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
