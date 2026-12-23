import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  BookOpen,
  BrainCircuit,
  CheckCircle2,
  Code2,
  ExternalLink,
  Loader2,
  Lock,
  MessageSquare,
  RefreshCw,
  ShieldCheck,
} from 'lucide-react';
import { toast } from 'sonner';
import { Button } from '@/components/ui/button';
import { getApiErrorMessage } from '@/lib/api';
import {
  emitJourneyUpdated,
  journeyApi,
  type RoadmapOverviewDto,
  type StepAttemptResult,
  type StepAttemptSession,
  type StepDetailDto,
} from '@/lib/journeyApi';
import { JourneyStatusBadge } from '@/components/shared/JourneyStatusBadge';

type WorkspaceSection = 'overview' | 'content' | 'practice' | 'resources' | 'assessment';

export const LearningWorkspacePage = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const requestedStepId = searchParams.get('stepId');

  const [loading, setLoading] = useState(true);
  const [roadmap, setRoadmap] = useState<RoadmapOverviewDto | null>(null);
  const [stepDetail, setStepDetail] = useState<StepDetailDto | null>(null);
  const [lockedError, setLockedError] = useState<string | null>(null);
  const [section, setSection] = useState<WorkspaceSection>('overview');

  const [session, setSession] = useState<StepAttemptSession | null>(null);
  const [answers, setAnswers] = useState<Record<number, number>>({});
  const [startingExam, setStartingExam] = useState(false);
  const [submittingExam, setSubmittingExam] = useState(false);
  const [lastResult, setLastResult] = useState<StepAttemptResult | null>(null);

  const loadWorkspace = useCallback(async () => {
    setLoading(true);
    setLockedError(null);
    setSession(null);
    setLastResult(null);
    try {
      const rm = await journeyApi.getRoadmap();
      setRoadmap(rm);

      const target = requestedStepId
        ? rm.steps.find((s) => String(s.id) === requestedStepId)
        : rm.steps.find((s) => s.status !== 'COMPLETED' && s.status !== 'LOCKED') ?? rm.steps[rm.steps.length - 1];

      if (!target) {
        setLockedError('No milestones found in your active roadmap.');
        return;
      }

      if (target.status === 'LOCKED') {
        setStepDetail(null);
        setLockedError(`Step ${target.stepNumber} (${target.title}) is locked. ${target.unlockRequirement}`);
        return;
      }

      const detail = await journeyApi.getStepDetail(target.id);
      setStepDetail(detail);
      if (detail.status === 'AVAILABLE') {
        await journeyApi.startStep(detail.id).catch(() => {});
        setStepDetail((prev) => (prev ? { ...prev, status: 'IN_PROGRESS' } : prev));
        emitJourneyUpdated();
      }
    } catch (err: unknown) {
      const status = (err as { response?: { status?: number } })?.response?.status;
      setLockedError(
        status === 403
          ? getApiErrorMessage(err, 'This milestone is locked by backend authorization.')
          : getApiErrorMessage(err, 'Select a domain first to open the Learning Workspace.')
      );
    } finally {
      setLoading(false);
    }
  }, [requestedStepId]);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (active) void loadWorkspace();
    });
    return () => {
      active = false;
    };
  }, [loadWorkspace]);

  const handleStartExam = async () => {
    if (!stepDetail) return;
    setStartingExam(true);
    setLastResult(null);
    try {
      const s = await journeyApi.startStepAssessment(stepDetail.id);
      setSession(s);
      setAnswers({});
      setSection('assessment');
      emitJourneyUpdated();
      toast.success(`Attempt #${s.attemptNumber} started — unique questions generated.`);
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Failed to generate mastery assessment.'));
    } finally {
      setStartingExam(false);
    }
  };

  const handleSubmitExam = async () => {
    if (!stepDetail || !session) return;
    if (Object.keys(answers).length < session.questions.length) {
      toast.warning(`Answer all ${session.questions.length} questions before submitting.`);
      return;
    }
    setSubmittingExam(true);
    try {
      const ordered = session.questions.map((_, idx) => answers[idx] ?? -1);
      const res = await journeyApi.submitStepAssessment(stepDetail.id, ordered);
      setLastResult(res);
      setSession(null);
      emitJourneyUpdated();

      if (res.passed) {
        toast.success(`Passed with ${res.scorePct}%! ${res.allStepsCompleted ? 'Final Certification unlocked!' : 'Next milestone unlocked!'}`);
      } else {
        toast.error(`Scored ${res.scorePct}% (need ${res.passThreshold}%). Revision required — retry with new questions.`);
      }

      const refreshed = await journeyApi.getRoadmap();
      setRoadmap(refreshed);
      const updatedDetail = await journeyApi.getStepDetail(stepDetail.id);
      setStepDetail(updatedDetail);
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Failed to submit assessment.'));
    } finally {
      setSubmittingExam(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
      </div>
    );
  }

  if (lockedError && !stepDetail) {
    return (
      <div className="max-w-xl mx-auto p-6 mt-12 rounded-xl border border-slate-200 bg-white text-center space-y-4">
        <div className="w-12 h-12 rounded-full bg-slate-100 mx-auto flex items-center justify-center">
          <Lock className="h-6 w-6 text-slate-500" />
        </div>
        <h2 className="text-xl font-bold text-slate-900">Milestone Restricted</h2>
        <p className="text-sm text-slate-600">{lockedError}</p>
        <Button onClick={() => navigate(roadmap ? '/journey/roadmap' : '/journey/domains')}>
          {roadmap ? 'Back to Roadmap' : 'Select Domain'} <ArrowRight className="h-4 w-4" />
        </Button>
      </div>
    );
  }

  if (!stepDetail || !roadmap) return null;

  const tabs: { id: WorkspaceSection; label: string; icon: typeof BookOpen }[] = [
    { id: 'overview', label: 'A. Overview', icon: BookOpen },
    { id: 'content', label: 'B. Core Content', icon: ShieldCheck },
    { id: 'practice', label: 'C. Practice', icon: Code2 },
    { id: 'resources', label: 'D. Resources', icon: ExternalLink },
    { id: 'assessment', label: `F. Mastery Test (${stepDetail.passThreshold}%)`, icon: BrainCircuit },
  ];

  return (
    <div className="max-w-6xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      {/* Header & Step Switcher */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2 mb-1">
            <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
              Stage 05 · Step {stepDetail.stepNumber} of {roadmap.totalSteps}
            </span>
            <JourneyStatusBadge state={stepDetail.status} compact />
          </div>
          <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900">
            {stepDetail.title}
          </h1>
          <p className="text-sm text-slate-600 mt-1">
            Estimated time: {stepDetail.estimatedTime} · Pass threshold: {stepDetail.passThreshold}% · Best score: {stepDetail.bestScorePct}%
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => navigate('/chat')}>
            <MessageSquare className="h-4 w-4" /> Ask FutureForge AI Mentor
          </Button>
          <Button variant="outline" size="sm" onClick={() => navigate('/journey/roadmap')}>
            All Milestones
          </Button>
        </div>
      </div>

      {/* Horizontal Step Pill Bar */}
      <div className="flex gap-2 overflow-x-auto pb-1">
        {roadmap.steps.map((s) => {
          const isLocked = s.status === 'LOCKED';
          const isCurrent = s.id === stepDetail.id;
          return (
            <button
              key={s.id}
              type="button"
              disabled={isLocked}
              onClick={() => setSearchParams({ stepId: String(s.id) })}
              className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-semibold whitespace-nowrap transition-colors ${
                isCurrent
                  ? 'border-cyan-600 bg-cyan-600 text-white'
                  : isLocked
                    ? 'border-slate-200 bg-slate-100 text-slate-400 cursor-not-allowed'
                    : s.status === 'COMPLETED'
                      ? 'border-emerald-200 bg-emerald-50 text-emerald-800 hover:bg-emerald-100'
                      : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              {isLocked ? <Lock className="h-3 w-3" /> : s.status === 'COMPLETED' ? <CheckCircle2 className="h-3 w-3" /> : null}
              <span>Step {s.stepNumber}</span>
            </button>
          );
        })}
      </div>

      {/* Section Tabs */}
      <div className="flex gap-1.5 overflow-x-auto border-b border-slate-200">
        {tabs.map((t) => {
          const Icon = t.icon;
          const active = section === t.id;
          return (
            <button
              key={t.id}
              type="button"
              onClick={() => setSection(t.id)}
              className={`inline-flex items-center gap-1.5 px-3.5 py-2.5 text-xs sm:text-sm font-semibold border-b-2 whitespace-nowrap transition-colors ${
                active
                  ? 'border-cyan-600 text-cyan-800 bg-cyan-50/40'
                  : 'border-transparent text-slate-500 hover:text-slate-800'
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" />
              <span>{t.label}</span>
            </button>
          );
        })}
      </div>

      {/* A. Learning Overview */}
      {section === 'overview' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2 md:col-span-2">
            <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500">Learning Objective</h2>
            <p className="text-sm text-slate-800 leading-relaxed">{stepDetail.objective}</p>
          </div>
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2">
            <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500">Prerequisites</h2>
            <p className="text-sm text-slate-700 leading-relaxed">{stepDetail.prerequisites || 'Completed previous milestones or baseline knowledge.'}</p>
          </div>
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2">
            <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500">Expected Outcomes</h2>
            <p className="text-sm text-slate-700 leading-relaxed">{stepDetail.expectedOutcomes || 'Demonstrated mastery of core concepts at 95%+.'}</p>
          </div>
          <div className="rounded-xl border border-cyan-200 bg-cyan-50/60 p-5 md:col-span-2 flex flex-wrap items-center justify-between gap-4">
            <div className="text-sm text-cyan-950">
              <p className="font-bold">E. FutureForge AI Mentor Assistance</p>
              <p className="text-xs text-cyan-800 mt-0.5">
                Stuck on a concept? Your AI Mentor already knows your active milestone, baseline gaps, and attempt history.
              </p>
            </div>
            <div className="flex gap-2">
              <Button variant="outline" size="sm" onClick={() => navigate('/chat')}>
                Open AI Mentor
              </Button>
              <Button size="sm" onClick={() => setSection('content')}>
                Start Studying <ArrowRight className="h-4 w-4" />
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* B. In-Depth Learning Content */}
      {section === 'content' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <ContentListCard title="Core Concepts" items={stepDetail.learningContent.coreConcepts} />
          <ContentListCard title="Detailed Topic Breakdown" items={stepDetail.learningContent.topicBreakdown} />
          {stepDetail.learningContent.fundamentals && (
            <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">Fundamentals</h3>
              <p className="text-sm text-slate-700 leading-relaxed">{stepDetail.learningContent.fundamentals}</p>
            </div>
          )}
          {stepDetail.learningContent.advancedNotes && (
            <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">Advanced Depth</h3>
              <p className="text-sm text-slate-700 leading-relaxed">{stepDetail.learningContent.advancedNotes}</p>
            </div>
          )}
          <ContentListCard title="Real-World Examples" items={stepDetail.learningContent.realWorldExamples} />
          <ContentListCard title="Practical Use Cases" items={stepDetail.learningContent.practicalUseCases} />
          <ContentListCard title="Common Mistakes to Avoid" items={stepDetail.learningContent.commonMistakes} />
          <ContentListCard title="Industry Applications" items={stepDetail.learningContent.industryApplications} />
        </div>
      )}

      {/* C. Practice & Implementation */}
      {section === 'practice' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <ContentListCard title="Practice Questions" items={stepDetail.practice.practiceQuestions} />
          <ContentListCard title="Conceptual Exercises" items={stepDetail.practice.conceptualExercises} />
          <ContentListCard title="Practical Assignments" items={stepDetail.practice.practicalAssignments} />
          {stepDetail.practice.problemStatement && (
            <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2">
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">Real-World Problem Statement</h3>
              <p className="text-sm text-slate-700 leading-relaxed">{stepDetail.practice.problemStatement}</p>
            </div>
          )}
          {stepDetail.practice.miniProject && (
            <div className="rounded-xl border border-cyan-200 bg-cyan-50/50 p-5 space-y-2">
              <h3 className="text-xs font-bold uppercase tracking-wider text-cyan-800">Mini-Project</h3>
              <p className="text-sm text-cyan-950 leading-relaxed">{stepDetail.practice.miniProject}</p>
            </div>
          )}
          {stepDetail.practice.codingChallenge && (
            <div className="rounded-xl border border-slate-200 bg-slate-900 text-slate-100 p-5 space-y-2">
              <h3 className="text-xs font-bold uppercase tracking-wider text-cyan-400">Implementation / Coding Challenge</h3>
              <p className="text-sm text-slate-200 leading-relaxed font-mono">{stepDetail.practice.codingChallenge}</p>
            </div>
          )}
        </div>
      )}

      {/* D. Validated External Resources */}
      {section === 'resources' && (
        <div className="space-y-3">
          <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs text-emerald-900 flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-emerald-600 shrink-0" />
            <span>Every external link below has been validated server-side against fake/local URLs before display.</span>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {(stepDetail.resources ?? []).map((res, idx) => (
              <a
                key={`${res.url}-${idx}`}
                href={res.url}
                target="_blank"
                rel="noopener noreferrer"
                className="rounded-xl border border-slate-200 bg-white p-4 flex items-center justify-between gap-3 hover:border-cyan-400 hover:shadow-sm transition-all"
              >
                <div className="min-w-0">
                  <span className="text-[10px] font-bold uppercase tracking-wider px-2 py-0.5 rounded bg-cyan-50 text-cyan-800 border border-cyan-200">
                    {res.type || 'RESOURCE'}
                  </span>
                  <h3 className="text-sm font-bold text-slate-900 mt-1.5 truncate">{res.title}</h3>
                  <p className="text-xs text-slate-500 truncate mt-0.5">{res.url}</p>
                </div>
                <ExternalLink className="h-4 w-4 text-slate-400 shrink-0" />
              </a>
            ))}
          </div>
        </div>
      )}

      {/* F. Step-Wise Mastery Assessment (95%, Unlimited Unique Retries) */}
      {section === 'assessment' && (
        <div className="space-y-5">
          {lastResult && (
            <div
              className={`rounded-xl border p-5 space-y-3 ${
                lastResult.passed ? 'border-emerald-300 bg-emerald-50' : 'border-rose-300 bg-rose-50'
              }`}
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  {lastResult.passed ? (
                    <CheckCircle2 className="h-5 w-5 text-emerald-600" />
                  ) : (
                    <AlertTriangle className="h-5 w-5 text-rose-600" />
                  )}
                  <h3 className="text-base font-bold text-slate-900">
                    Attempt #{lastResult.attemptNumber}: {lastResult.scorePct}% ({lastResult.passed ? 'Mastery Passed' : 'Revision Required'})
                  </h3>
                </div>
                <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-white border border-slate-200">
                  Threshold: {lastResult.passThreshold}%
                </span>
              </div>
              <p className="text-sm text-slate-800">{lastResult.feedback}</p>
              {lastResult.weakAreas.length > 0 && (
                <p className="text-xs text-rose-900">
                  <strong>Weak Concepts:</strong> {lastResult.weakAreas.join(', ')}
                </p>
              )}
              {lastResult.revisionRecommendations?.length > 0 && (
                <ul className="list-disc pl-5 text-xs text-slate-700 space-y-0.5">
                  {lastResult.revisionRecommendations.map((r, i) => <li key={i}>{r}</li>)}
                </ul>
              )}
              <div className="flex flex-wrap gap-2 pt-1">
                {lastResult.allStepsCompleted ? (
                  <Button onClick={() => navigate('/journey/final-certification')}>
                    Proceed to Final Certification <ArrowRight className="h-4 w-4" />
                  </Button>
                ) : lastResult.unlockedNextStep ? (
                  <Button onClick={() => navigate('/journey/roadmap')}>
                    Continue to Next Milestone <ArrowRight className="h-4 w-4" />
                  </Button>
                ) : null}
                {!lastResult.passed && (
                  <Button variant="outline" onClick={handleStartExam} disabled={startingExam}>
                    <RefreshCw className="h-4 w-4" /> Retry With New Unique Questions
                  </Button>
                )}
              </div>
            </div>
          )}

          {!session ? (
            <div className="rounded-xl border border-slate-200 bg-white p-6 space-y-4">
              <div className="flex items-start justify-between gap-4 flex-wrap">
                <div>
                  <h2 className="text-lg font-bold text-slate-900">Milestone Mastery Assessment</h2>
                  <p className="text-sm text-slate-600 mt-1">
                    Minimum <strong>{stepDetail.passThreshold}%</strong> required to unlock the next milestone. Unlimited retries with escalating difficulty and semantic deduplication so questions never repeat.
                  </p>
                </div>
                <div className="text-right text-xs text-slate-500">
                  <p>Attempts completed: <strong>{stepDetail.attemptsCount}</strong></p>
                  <p>Best score: <strong>{stepDetail.bestScorePct}%</strong></p>
                </div>
              </div>
              <div className="flex justify-end">
                <Button onClick={handleStartExam} disabled={startingExam}>
                  {startingExam ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" /> Generating Unique Questions...
                    </>
                  ) : (
                    <>
                      <BrainCircuit className="h-4 w-4" />
                      {stepDetail.hasActiveAssessment
                        ? 'Resume Active Assessment'
                        : stepDetail.attemptsCount > 0
                          ? `Start Retry Attempt #${stepDetail.attemptsCount + 1}`
                          : 'Start Mastery Assessment'}
                    </>
                  )}
                </Button>
              </div>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 flex flex-wrap items-center justify-between gap-2 text-xs font-semibold text-amber-900">
                <span>
                  Attempt #{session.attemptNumber} {session.difficultyLevel ? `· Difficulty: ${session.difficultyLevel}` : ''} · Pass: {session.passThreshold}%
                </span>
                <span>{Object.keys(answers).length} / {session.questions.length} Answered</span>
              </div>

              {session.questions.map((q, idx) => (
                <div key={q.id ?? idx} className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-bold px-2 py-0.5 rounded bg-slate-900 text-white">Q{idx + 1}</span>
                    {q.topic && <span className="text-[11px] text-slate-500 font-medium">{q.topic}</span>}
                  </div>
                  <p className="text-sm font-medium text-slate-900 leading-relaxed">{q.question}</p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    {q.options.map((opt, optIdx) => {
                      const picked = answers[idx] === optIdx;
                      return (
                        <button
                          key={optIdx}
                          type="button"
                          onClick={() => setAnswers((prev) => ({ ...prev, [idx]: optIdx }))}
                          className={`text-left rounded-lg border px-3 py-2 text-xs sm:text-sm transition-colors ${
                            picked
                              ? 'border-cyan-600 bg-cyan-50 text-cyan-950 font-medium'
                              : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                          }`}
                        >
                          <span className="font-bold text-cyan-700 mr-1.5">{String.fromCharCode(65 + optIdx)}.</span>
                          {opt}
                        </button>
                      );
                    })}
                  </div>
                </div>
              ))}

              <div className="flex justify-end">
                <Button onClick={handleSubmitExam} disabled={submittingExam} size="lg">
                  {submittingExam ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" /> Scoring & Analyzing...
                    </>
                  ) : (
                    <>
                      <CheckCircle2 className="h-4 w-4" /> Submit Mastery Assessment
                    </>
                  )}
                </Button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

function ContentListCard({ title, items }: { title: string; items?: string[] }) {
  if (!items || items.length === 0) return null;
  return (
    <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2.5">
      <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">{title}</h3>
      <ul className="list-disc pl-4 space-y-1.5 text-sm text-slate-700 leading-relaxed">
        {items.map((it, idx) => (
          <li key={idx}>{it}</li>
        ))}
      </ul>
    </div>
  );
}

export default LearningWorkspacePage;
