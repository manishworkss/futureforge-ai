import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  Award,
  CheckCircle2,
  Clock,
  Loader2,
  Lock,
  Target,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Progress } from '@/components/ui/progress';
import { getApiErrorMessage } from '@/lib/api';
import {
  journeyApi,
  type RoadmapOverviewDto,
} from '@/lib/journeyApi';
import { JourneyStatusBadge } from '@/components/shared/JourneyStatusBadge';

export const PersonalizedRoadmapPage = () => {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [roadmap, setRoadmap] = useState<RoadmapOverviewDto | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadRoadmap = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await journeyApi.getRoadmap();
      setRoadmap(data);
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Select a domain first to generate your personalized roadmap.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (active) void loadRoadmap();
    });
    return () => {
      active = false;
    };
  }, [loadRoadmap]);

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
      </div>
    );
  }

  if (errorMsg || !roadmap) {
    return (
      <div className="max-w-xl mx-auto p-6 mt-12 rounded-xl border border-slate-200 bg-white text-center space-y-4">
        <div className="w-12 h-12 rounded-full bg-slate-100 mx-auto flex items-center justify-center">
          <Lock className="h-6 w-6 text-slate-500" />
        </div>
        <h2 className="text-xl font-bold text-slate-900">Roadmap Locked</h2>
        <p className="text-sm text-slate-600">{errorMsg}</p>
        <Button onClick={() => navigate('/journey/domains')}>
          Go to Domain Selection <ArrowRight className="h-4 w-4" />
        </Button>
      </div>
    );
  }

  const allCompleted = roadmap.completedSteps === roadmap.totalSteps && roadmap.totalSteps > 0;

  return (
    <div className="max-w-5xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 mb-1">
            <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
              Stage 04 · Sequential Mastery Path
            </span>
            <JourneyStatusBadge state={allCompleted ? 'COMPLETED' : 'IN_PROGRESS'} compact />
          </div>
          <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900">
            {roadmap.domainName} Roadmap
          </h1>
          <p className="text-sm text-slate-600 mt-1">
            Each milestone unlocks only after passing the previous mastery assessment at {roadmap.stepPassThreshold}%+.
          </p>
        </div>
        <Button
          onClick={() => navigate(allCompleted ? '/journey/final-certification' : '/journey/learn')}
        >
          {allCompleted ? 'Proceed to Final Certification' : 'Open Active Milestone'}
          <ArrowRight className="h-4 w-4" />
        </Button>
      </div>

      {/* Overview Metrics */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Current Level</p>
          <p className="text-lg font-bold text-slate-900 mt-1">{roadmap.currentLevel}</p>
          <p className="text-xs text-slate-500">Target: {roadmap.targetLevel}</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Milestones</p>
          <p className="text-lg font-bold text-slate-900 mt-1 tabular-nums">
            {roadmap.completedSteps} / {roadmap.totalSteps}
          </p>
          <p className="text-xs text-slate-500">Completed</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Estimated Duration</p>
          <p className="text-lg font-bold text-slate-900 mt-1">{roadmap.estimatedDuration}</p>
          <p className="text-xs text-slate-500">Self-paced mastery</p>
        </div>
        <div className="rounded-xl border border-cyan-200 bg-cyan-50 p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-cyan-800">Overall Progress</p>
          <p className="text-2xl font-extrabold text-cyan-900 mt-0.5 tabular-nums">{roadmap.progressPct}%</p>
          <Progress value={roadmap.progressPct} className="h-1.5 mt-2 bg-cyan-200/70 [&>div]:bg-cyan-700" />
        </div>
      </div>

      {/* Skills & Final Objectives */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
          <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500 flex items-center gap-1.5">
            <Target className="h-4 w-4 text-cyan-600" /> Skills to Acquire
          </h2>
          <div className="flex flex-wrap gap-2">
            {(roadmap.skillsToAcquire ?? []).map((skill) => (
              <span
                key={skill}
                className="px-2.5 py-1 rounded-lg bg-slate-100 border border-slate-200 text-xs font-medium text-slate-800"
              >
                {skill}
              </span>
            ))}
          </div>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-2.5">
          <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500 flex items-center gap-1.5">
            <Award className="h-4 w-4 text-cyan-600" /> Final Learning Objectives
          </h2>
          <ul className="list-disc pl-4 space-y-1 text-xs text-slate-700">
            {(roadmap.finalObjectives ?? []).map((obj, idx) => (
              <li key={idx}>{obj}</li>
            ))}
          </ul>
        </div>
      </div>

      {/* Sequential Milestones List — Locked milestones NEVER expose learning content/URLs */}
      <div className="space-y-3">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">
          Milestone Sequence
        </h2>

        {roadmap.steps.map((step) => {
          const isLocked = step.status === 'LOCKED';
          const isDone = step.status === 'COMPLETED';
          return (
            <div
              key={step.id}
              className={`rounded-xl border p-5 transition-all flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
                isLocked
                  ? 'border-slate-200 bg-slate-50/80 opacity-90'
                  : isDone
                    ? 'border-emerald-200 bg-white'
                    : 'border-cyan-300 bg-white shadow-xs'
              }`}
            >
              <div className="space-y-1.5 min-w-0">
                <div className="flex flex-wrap items-center gap-2">
                  <span
                    className={`inline-flex items-center justify-center w-7 h-7 rounded-lg text-xs font-bold shrink-0 ${
                      isLocked
                        ? 'bg-slate-200 text-slate-500'
                        : isDone
                          ? 'bg-emerald-100 text-emerald-700'
                          : 'bg-cyan-600 text-white'
                    }`}
                  >
                    {isLocked ? <Lock className="h-3.5 w-3.5" /> : isDone ? <CheckCircle2 className="h-4 w-4" /> : step.stepNumber}
                  </span>
                  <h3 className={`text-base font-bold ${isLocked ? 'text-slate-600' : 'text-slate-900'}`}>
                    Step {step.stepNumber}: {step.title}
                  </h3>
                  <JourneyStatusBadge state={step.status} compact />
                </div>

                <p className="text-sm text-slate-600 pl-9">{step.objective}</p>

                <div className="flex flex-wrap items-center gap-4 pl-9 text-xs text-slate-500 pt-0.5">
                  <span className="inline-flex items-center gap-1">
                    <Clock className="h-3.5 w-3.5" /> {step.estimatedTime}
                  </span>
                  {isLocked ? (
                    <span className="font-medium text-slate-600">
                      Unlock requirement: {step.unlockRequirement}
                    </span>
                  ) : (
                    <span>
                      Attempts: {step.attemptsCount} · Best Score: {step.bestScorePct}%
                    </span>
                  )}
                </div>
              </div>

              <div className="pl-9 sm:pl-0 shrink-0">
                {isLocked ? (
                  <Button variant="outline" disabled>
                    <Lock className="h-4 w-4" /> Locked
                  </Button>
                ) : (
                  <Button
                    variant={isDone ? 'outline' : 'default'}
                    onClick={() => navigate(`/journey/learn?stepId=${step.id}`)}
                  >
                    {isDone ? 'Revise Step' : 'Open Workspace'} <ArrowRight className="h-4 w-4" />
                  </Button>
                )}
              </div>
            </div>
          );
        })}

        {/* Final Certification Row */}
        <div
          className={`rounded-xl border p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
            allCompleted ? 'border-teal-300 bg-teal-50/50' : 'border-slate-200 bg-slate-50'
          }`}
        >
          <div className="flex items-start gap-3">
            <div
              className={`w-8 h-8 rounded-lg flex items-center justify-center shrink-0 ${
                allCompleted ? 'bg-teal-600 text-white' : 'bg-slate-200 text-slate-500'
              }`}
            >
              {allCompleted ? <Award className="h-4 w-4" /> : <Lock className="h-4 w-4" />}
            </div>
            <div>
              <h3 className="text-base font-bold text-slate-900">
                Final Certification (Beginner · Intermediate · Advanced)
              </h3>
              <p className="text-xs text-slate-600 mt-0.5">
                {allCompleted
                  ? 'All roadmap milestones complete! Take all 3 final exams to unlock your verified certificate & HR matching.'
                  : 'Complete all milestones above at 95%+ mastery to unlock Final Certification.'}
              </p>
            </div>
          </div>
          <Button
            variant={allCompleted ? 'default' : 'outline'}
            disabled={!allCompleted}
            onClick={() => navigate('/journey/final-certification')}
          >
            {allCompleted ? 'Start Final Exams' : 'Locked'}
          </Button>
        </div>
      </div>
    </div>
  );
};

export default PersonalizedRoadmapPage;
