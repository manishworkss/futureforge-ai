import api from '@/lib/api';

export type JourneyState =
  | 'LOCKED'
  | 'AVAILABLE'
  | 'IN_PROGRESS'
  | 'ASSESSMENT_PENDING'
  | 'REVISION_REQUIRED'
  | 'COMPLETED'
  | 'CERTIFIED';

export interface JourneyPolicy {
  stepPassThreshold: number;
  finalPassThreshold: number;
  finalBeginnerMaxAttempts: number;
  finalIntermediateMaxAttempts: number;
  finalAdvancedMaxAttempts: number;
}

export interface JourneyStatus {
  profileCalibrated: boolean;
  states: {
    profile: JourneyState;
    initialAssessment: JourneyState;
    domainSelection: JourneyState;
    roadmap: JourneyState;
    learningWorkspace: JourneyState;
    assessments: JourneyState;
    finalCertification: JourneyState;
    skillReport: JourneyState;
    careerOpportunities: JourneyState;
  };
  overallProgressPct: number;
  nextRoute: string;
  nextActionLabel: string;
  initialLevel: string | null;
  initialScore: number | null;
  selectedDomain: string | null;
  completedSteps: number;
  totalSteps: number;
  certified: boolean;
  certificateCode: string | null;
  activeExamInProgress: boolean;
  policy: JourneyPolicy;
}

export interface AssessmentQuestion {
  id: number;
  level?: string;
  category?: string;
  topic?: string;
  marks?: number;
  question: string;
  options: string[];
  correctIndex?: number;
  explanation?: string;
}

export interface InitialAssessmentAnalysis {
  summary?: string;
  strongAreas?: string[];
  weakAreas?: string[];
  skillGaps?: string[];
  recommendedLearningAreas?: string[];
  careerSuitability?: string;
}

export interface InitialAssessmentDto {
  id: number;
  status: 'IN_PROGRESS' | 'SUBMITTED';
  totalScore: number | null;
  maxScore: number;
  beginnerScore: number | null;
  intermediateScore: number | null;
  advancedScore: number | null;
  assignedLevel: string | null;
  timeTakenSeconds: number | null;
  startedAt: string;
  submittedAt: string | null;
  questions: AssessmentQuestion[];
  analysis?: InitialAssessmentAnalysis;
}

export interface DomainOption {
  domainName: string;
  isCustom?: boolean;
  description: string;
  compatibilityScore: number;
  compatibilityExplanation: string;
  requiredSkills: string[];
  matchingSkills: string[];
  missingSkills: string[];
  careerOpportunities: string[];
  estimatedDuration: string;
  recommendedStartLevel: string;
  reason: string;
}

export interface DomainStateDto {
  recommendations: DomainOption[];
  selectedDomain: DomainOption | null;
}

export interface RoadmapStepSummary {
  id: number;
  stepNumber: number;
  title: string;
  objective: string;
  status: JourneyState;
  estimatedTime: string;
  bestScorePct: number;
  attemptsCount: number;
  unlockRequirement: string;
}

export interface RoadmapOverviewDto {
  id: number;
  domainName: string;
  currentLevel: string;
  targetLevel: string;
  totalSteps: number;
  completedSteps: number;
  progressPct: number;
  estimatedDuration: string;
  skillsToAcquire: string[];
  finalObjectives: string[];
  status: string;
  steps: RoadmapStepSummary[];
  stepPassThreshold: number;
}

export interface LearningResource {
  title: string;
  url: string;
  type: string;
  validated?: boolean;
}

export interface StepDetailDto {
  id: number;
  stepNumber: number;
  title: string;
  objective: string;
  prerequisites: string;
  expectedOutcomes: string;
  estimatedTime: string;
  status: JourneyState;
  bestScorePct: number;
  attemptsCount: number;
  passThreshold: number;
  learningContent: {
    coreConcepts?: string[];
    topicBreakdown?: string[];
    fundamentals?: string;
    advancedNotes?: string;
    realWorldExamples?: string[];
    practicalUseCases?: string[];
    commonMistakes?: string[];
    industryApplications?: string[];
  };
  practice: {
    practiceQuestions?: string[];
    conceptualExercises?: string[];
    practicalAssignments?: string[];
    problemStatement?: string;
    miniProject?: string;
    codingChallenge?: string;
  };
  resources: LearningResource[];
  hasActiveAssessment: boolean;
}

export interface StepAttemptSession {
  stepId: number;
  stepTitle: string;
  attemptNumber: number;
  difficultyLevel?: string;
  passThreshold: number;
  questions: AssessmentQuestion[];
}

export interface StepAttemptResult {
  attemptId: number;
  attemptNumber: number;
  scorePct: number;
  passThreshold: number;
  passed: boolean;
  unlockedNextStep: boolean;
  allStepsCompleted: boolean;
  weakAreas: string[];
  feedback: string;
  revisionRecommendations: string[];
}

export interface FinalExamSummary {
  id: number;
  tier: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
  status: string;
  attemptsUsed: number;
  maxAttempts: number;
  passThreshold: number;
  passed: boolean;
  bestScorePct: number;
  passedAt: string | null;
}

export interface FinalExamSession {
  tier: string;
  attemptNumber: number;
  maxAttempts: number;
  passThreshold: number;
  questions: AssessmentQuestion[];
}

export interface FinalExamResult {
  tier: string;
  scorePct: number;
  passThreshold: number;
  passed: boolean;
  attemptsUsed: number;
  maxAttempts: number;
  weakAreas: string[];
  feedback: string;
  allFinalsPassed: boolean;
  certificateCode: string;
}

export interface CertificateDto {
  certificateCode: string;
  studentName: string;
  domainName: string;
  certificationTitle: string;
  achievementLevel: string;
  competencies: string[];
  verificationUrl: string;
  signatureHash: string;
  issuedAt: string;
  verified?: boolean;
}

export interface SkillReportDto {
  studentName?: string;
  domain?: string;
  initialLevel?: string;
  initialScore?: string;
  finalLevel?: string;
  completedMilestones?: number;
  totalStepAttempts?: number;
  averageStepScorePct?: number;
  finalExamScores?: Record<string, number>;
  verifiedSkills?: string[];
  certificateCode?: string;
  verificationUrl?: string;
  aiNarrative?: {
    professionalSummary?: string;
    jobReadinessEvaluation?: string;
    recommendedJobRoles?: string[];
    remainingWeaknesses?: string[];
  };
}

export interface AssessmentHistoryDto {
  initialAssessment?: InitialAssessmentDto;
  stepAttempts: Array<{
    id: number;
    stepId: number;
    stepTitle: string;
    attemptNumber: number;
    difficultyLevel: string;
    scorePct: number;
    passed: boolean;
    timeTakenSeconds: number;
    weakAreas: string[];
    aiFeedback: string;
    submittedAt: string;
  }>;
  finalAttempts: Array<{
    id: number;
    tier: string;
    attemptNumber: number;
    scorePct: number;
    passed: boolean;
    timeTakenSeconds: number;
    weakAreas: string[];
    aiFeedback: string;
    submittedAt: string;
  }>;
}

export interface OpportunitiesDto {
  consent: { shareWithHr: boolean; consentedAt: string };
  matchedPartners: Array<{
    matchId: number;
    companyName: string;
    location: string;
    hiringDomains: string;
    matchScore: number;
    status: string;
  }>;
  invitations: Array<{
    id: number;
    companyName: string;
    roleTitle: string;
    scheduledAt: string;
    interviewMode: string;
    message: string;
    status: string;
    createdAt: string;
  }>;
}

export const JOURNEY_UPDATED_EVENT = 'ff:journey-updated';

export function emitJourneyUpdated() {
  window.dispatchEvent(new Event(JOURNEY_UPDATED_EVENT));
}

export const journeyApi = {
  getStatus: async (): Promise<JourneyStatus> => {
    const res = await api.get('/api/journey/status');
    return res.data.data;
  },
  getInitialAssessment: async (): Promise<InitialAssessmentDto> => {
    const res = await api.get('/api/journey/initial-assessment');
    return res.data.data;
  },
  startInitialAssessment: async (): Promise<InitialAssessmentDto> => {
    const res = await api.post('/api/journey/initial-assessment/start');
    return res.data.data;
  },
  submitInitialAssessment: async (answers: number[]): Promise<InitialAssessmentDto> => {
    const res = await api.post('/api/journey/initial-assessment/submit', { answers });
    return res.data.data;
  },
  getDomains: async (): Promise<DomainStateDto> => {
    const res = await api.get('/api/journey/domains');
    return res.data.data;
  },
  recommendDomains: async (): Promise<DomainOption[]> => {
    const res = await api.post('/api/journey/domains/recommend');
    return res.data.data;
  },
  selectDomain: async (domainName: string, custom: boolean): Promise<{ selectedDomain: DomainOption; roadmap: RoadmapOverviewDto }> => {
    const res = await api.post('/api/journey/domains/select', { domainName, custom });
    return res.data.data;
  },
  getRoadmap: async (): Promise<RoadmapOverviewDto> => {
    const res = await api.get('/api/journey/roadmap');
    return res.data.data;
  },
  getStepDetail: async (stepId: number): Promise<StepDetailDto> => {
    const res = await api.get(`/api/journey/roadmap/steps/${stepId}`);
    return res.data.data;
  },
  startStep: async (stepId: number): Promise<StepDetailDto> => {
    const res = await api.post(`/api/journey/roadmap/steps/${stepId}/start`);
    return res.data.data;
  },
  startStepAssessment: async (stepId: number): Promise<StepAttemptSession> => {
    const res = await api.post(`/api/journey/roadmap/steps/${stepId}/assessment/start`);
    return res.data.data;
  },
  submitStepAssessment: async (stepId: number, answers: number[]): Promise<StepAttemptResult> => {
    const res = await api.post(`/api/journey/roadmap/steps/${stepId}/assessment/submit`, { answers });
    return res.data.data;
  },
  getAssessmentHistory: async (): Promise<AssessmentHistoryDto> => {
    const res = await api.get('/api/journey/assessments/history');
    return res.data.data;
  },
  getFinalExams: async (): Promise<FinalExamSummary[]> => {
    const res = await api.get('/api/journey/final-exams');
    return res.data.data;
  },
  startFinalExam: async (tier: string): Promise<FinalExamSession> => {
    const res = await api.post(`/api/journey/final-exams/${tier}/start`);
    return res.data.data;
  },
  submitFinalExam: async (tier: string, answers: number[]): Promise<FinalExamResult> => {
    const res = await api.post(`/api/journey/final-exams/${tier}/submit`, { answers });
    return res.data.data;
  },
  getCertificate: async (): Promise<CertificateDto> => {
    const res = await api.get('/api/journey/certificate');
    return res.data.data;
  },
  downloadCertificatePdf: async (): Promise<Blob> => {
    const res = await api.get('/api/journey/certificate/pdf', { responseType: 'blob' });
    return new Blob([res.data], { type: 'application/pdf' });
  },
  verifyCertificatePublic: async (certificateCode: string): Promise<CertificateDto> => {
    const res = await api.get(`/api/public/certificates/${encodeURIComponent(certificateCode)}`);
    return res.data.data;
  },
  getSkillReport: async (): Promise<SkillReportDto> => {
    const res = await api.get('/api/journey/skill-report');
    return res.data.data;
  },
  getOpportunities: async (): Promise<OpportunitiesDto> => {
    const res = await api.get('/api/journey/opportunities');
    return res.data.data;
  },
  updateConsent: async (shareWithHr: boolean): Promise<{ shareWithHr: boolean; consentedAt: string }> => {
    const res = await api.put('/api/journey/consent', { shareWithHr });
    return res.data.data;
  },
};
