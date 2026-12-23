import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  BrainCircuit,
  CheckCircle2,
  Clock,
  Loader2,
  ShieldAlert,
  Sparkles,
  Target,
  TrendingUp,
} from 'lucide-react';
import { toast } from 'sonner';
import { Button } from '@/components/ui/button';
import { getApiErrorMessage } from '@/lib/api';
import {
  emitJourneyUpdated,
  journeyApi,
  type InitialAssessmentDto,
} from '@/lib/journeyApi';
import { JourneyStatusBadge } from '@/components/shared/JourneyStatusBadge';

export const InitialAssessmentPage = () => {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [starting, setStarting] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [assessment, setAssessment] = useState<InitialAssessmentDto | null>(null);
  const [answers, setAnswers] = useState<Record<number, number>>({});

  const loadAssessment = useCallback(async () => {
    setLoading(true);
    try {
      const data = await journeyApi.getInitialAssessment();
      setAssessment(data);
    } catch {
      setAssessment(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (active) void loadAssessment();
    });
    return () => {
      active = false;
    };
  }, [loadAssessment]);

  const handleStart = async () => {
    setStarting(true);
    try {
      const data = await journeyApi.startInitialAssessment();
      setAssessment(data);
      setAnswers({});
      emitJourneyUpdated();
      toast.success('Your personalized 30-mark baseline assessment is ready.');
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Could not start initial assessment.'));
    } finally {
      setStarting(false);
    }
  };

  const handleSubmit = async () => {
    if (!assessment) return;
    const total = assessment.questions.length;
    const answeredCount = Object.keys(answers).length;
    if (answeredCount < total) {
      toast.warning(`Please answer all ${total} questions before submitting (${answeredCount}/${total} done).`);
      return;
    }

    setSubmitting(true);
    try {
      const ordered = assessment.questions.map((_, idx) => answers[idx] ?? -1);
      const data = await journeyApi.submitInitialAssessment(ordered);
      setAssessment(data);
      emitJourneyUpdated();
      toast.success(`Baseline completed! Score: ${data.totalScore}/${data.maxScore} (${data.assignedLevel}).`);
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Submission failed. Please retry.'));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
      </div>
    );
  }

  return (
    <div className="max-w-5xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 mb-1">
            <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
              Stage 02 · One-Time Baseline
            </span>
            <JourneyStatusBadge
              state={
                !assessment
                  ? 'AVAILABLE'
                  : assessment.status === 'SUBMITTED'
                    ? 'COMPLETED'
                    : 'IN_PROGRESS'
              }
              compact
            />
          </div>
          <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900">
            Initial Knowledge Assessment
          </h1>
          <p className="text-sm text-slate-600 mt-1">
            30-mark personalized AI diagnostic (Beginner 10 · Intermediate 10 · Advanced 10) calibrated strictly from your profile.
          </p>
        </div>
        {assessment?.status === 'SUBMITTED' && (
          <Button onClick={() => navigate('/journey/domains')}>
            Go to Domain Selection <ArrowRight className="h-4 w-4" />
          </Button>
        )}
      </div>

      {/* Not started state */}
      {!assessment && (
        <div className="rounded-xl border border-slate-200 bg-white p-6 sm:p-8 space-y-6 shadow-xs">
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4">
              <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Beginner Section</p>
              <p className="text-xl font-bold text-slate-900 mt-1">10 Marks</p>
              <p className="text-xs text-slate-600 mt-1">5 core conceptual questions (0–10 → Beginner)</p>
            </div>
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4">
              <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Intermediate Section</p>
              <p className="text-xl font-bold text-slate-900 mt-1">10 Marks</p>
              <p className="text-xs text-slate-600 mt-1">5 practical scenario questions (11–20 → Intermediate)</p>
            </div>
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4">
              <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Advanced Section</p>
              <p className="text-xl font-bold text-slate-900 mt-1">10 Marks</p>
              <p className="text-xs text-slate-600 mt-1">5 problem-solving questions (21–30 → Advanced)</p>
            </div>
          </div>

          <div className="flex items-start gap-3 rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
            <ShieldAlert className="h-5 w-5 text-amber-600 shrink-0 mt-0.5" />
            <div>
              <p className="font-semibold">One-Time Baseline Evaluation</p>
              <p className="text-xs mt-1 leading-relaxed">
                This assessment can only be submitted once and permanently anchors your starting classification. While active, the FutureForge AI Mentor will not disclose answers.
              </p>
            </div>
          </div>

          <div className="flex justify-end">
            <Button onClick={handleStart} disabled={starting} size="lg">
              {starting ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" /> Generating Personalized Test...
                </>
              ) : (
                <>
                  <BrainCircuit className="h-4 w-4" /> Start 30-Mark Assessment
                </>
              )}
            </Button>
          </div>
        </div>
      )}

      {/* Active exam state */}
      {assessment && assessment.status === 'IN_PROGRESS' && (
        <div className="space-y-5">
          <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2 text-sm font-semibold text-amber-900">
              <Clock className="h-4 w-4 text-amber-600" />
              <span>Exam In Progress — Answer all {assessment.questions.length} questions</span>
            </div>
            <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-white border border-amber-200 text-amber-800">
              {Object.keys(answers).length} / {assessment.questions.length} Answered
            </span>
          </div>

          {assessment.questions.map((q, idx) => (
            <div key={q.id ?? idx} className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="text-xs font-bold px-2 py-0.5 rounded bg-slate-900 text-white">
                    Q{idx + 1}
                  </span>
                  {q.level && (
                    <span className="text-[11px] font-semibold uppercase tracking-wide px-2 py-0.5 rounded-full bg-cyan-50 text-cyan-800 border border-cyan-200">
                      {q.level}
                    </span>
                  )}
                  {q.category && (
                    <span className="text-[11px] font-medium px-2 py-0.5 rounded-full bg-slate-100 text-slate-600">
                      {q.category}
                    </span>
                  )}
                </div>
                <span className="text-xs font-semibold text-slate-500">{q.marks ?? 2} marks</span>
              </div>

              <p className="text-sm sm:text-base font-medium text-slate-900 leading-relaxed">{q.question}</p>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                {q.options.map((opt, optIdx) => {
                  const selected = answers[idx] === optIdx;
                  return (
                    <button
                      key={optIdx}
                      type="button"
                      onClick={() => setAnswers((prev) => ({ ...prev, [idx]: optIdx }))}
                      className={`text-left rounded-lg border px-3.5 py-2.5 text-sm transition-all ${
                        selected
                          ? 'border-cyan-600 bg-cyan-50 text-cyan-950 font-medium shadow-xs'
                          : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50 hover:border-slate-300'
                      }`}
                    >
                      <span className="font-bold mr-2 text-xs text-cyan-700">
                        {String.fromCharCode(65 + optIdx)}.
                      </span>
                      {opt}
                    </button>
                  );
                })}
              </div>
            </div>
          ))}

          <div className="flex items-center justify-between pt-2">
            <p className="text-xs text-slate-500">
              Submitting finalizes your one-time baseline score permanently.
            </p>
            <Button onClick={handleSubmit} disabled={submitting} size="lg">
              {submitting ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" /> Evaluating Answers...
                </>
              ) : (
                <>
                  <CheckCircle2 className="h-4 w-4" /> Submit Assessment
                </>
              )}
            </Button>
          </div>
        </div>
      )}

      {/* Completed analysis state */}
      {assessment && assessment.status === 'SUBMITTED' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="rounded-xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Total Score</p>
              <p className="text-3xl font-extrabold text-slate-900 mt-1 tabular-nums">
                {assessment.totalScore} / {assessment.maxScore}
              </p>
              <p className="text-xs text-slate-500 mt-1">Permanently recorded</p>
            </div>
            <div className="rounded-xl border border-cyan-200 bg-cyan-50 p-5">
              <p className="text-xs font-bold uppercase tracking-wider text-cyan-800">Assigned Level</p>
              <p className="text-2xl font-extrabold text-cyan-900 mt-1">
                {assessment.assignedLevel}
              </p>
              <p className="text-xs text-cyan-700 mt-1">Baseline tier</p>
            </div>
            <div className="rounded-xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Section Breakdown</p>
              <div className="text-xs text-slate-700 space-y-1 mt-2 font-medium">
                <div className="flex justify-between"><span>Beginner</span><span>{assessment.beginnerScore ?? 0} / 10</span></div>
                <div className="flex justify-between"><span>Intermediate</span><span>{assessment.intermediateScore ?? 0} / 10</span></div>
                <div className="flex justify-between"><span>Advanced</span><span>{assessment.advancedScore ?? 0} / 10</span></div>
              </div>
            </div>
            <div className="rounded-xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Time Taken</p>
              <p className="text-2xl font-bold text-slate-900 mt-1 tabular-nums">
                {Math.max(1, Math.round((assessment.timeTakenSeconds ?? 0) / 60))} min
              </p>
              <p className="text-xs text-slate-500 mt-1">Saved to Assessment History</p>
            </div>
          </div>

          {assessment.analysis && (
            <div className="rounded-xl border border-slate-200 bg-white p-6 space-y-5">
              <div className="flex items-center gap-2">
                <Sparkles className="h-5 w-5 text-cyan-600" />
                <h2 className="text-lg font-bold text-slate-900">AI Diagnostic Analysis</h2>
              </div>
              {assessment.analysis.summary && (
                <p className="text-sm text-slate-700 leading-relaxed">{assessment.analysis.summary}</p>
              )}

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="rounded-lg border border-emerald-200 bg-emerald-50/70 p-4 space-y-2">
                  <p className="text-xs font-bold uppercase tracking-wider text-emerald-800">Strong Areas</p>
                  <ul className="list-disc pl-4 space-y-1 text-xs text-emerald-900">
                    {(assessment.analysis.strongAreas ?? []).map((s, i) => <li key={i}>{s}</li>)}
                  </ul>
                </div>
                <div className="rounded-lg border border-rose-200 bg-rose-50/70 p-4 space-y-2">
                  <p className="text-xs font-bold uppercase tracking-wider text-rose-800">Weak Areas & Skill Gaps</p>
                  <ul className="list-disc pl-4 space-y-1 text-xs text-rose-900">
                    {[...(assessment.analysis.weakAreas ?? []), ...(assessment.analysis.skillGaps ?? [])].map((s, i) => (
                      <li key={i}>{s}</li>
                    ))}
                  </ul>
                </div>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 space-y-2">
                  <p className="text-xs font-bold uppercase tracking-wider text-slate-700 flex items-center gap-1.5">
                    <TrendingUp className="h-3.5 w-3.5 text-cyan-600" /> Recommended Learning Areas
                  </p>
                  <ul className="list-disc pl-4 space-y-1 text-xs text-slate-700">
                    {(assessment.analysis.recommendedLearningAreas ?? []).map((r, i) => <li key={i}>{r}</li>)}
                  </ul>
                </div>
                <div className="rounded-lg border border-cyan-200 bg-cyan-50/60 p-4 space-y-2">
                  <p className="text-xs font-bold uppercase tracking-wider text-cyan-800 flex items-center gap-1.5">
                    <Target className="h-3.5 w-3.5 text-cyan-700" /> Career Suitability
                  </p>
                  <p className="text-xs text-cyan-950 leading-relaxed">
                    {assessment.analysis.careerSuitability || 'Ready to explore matched career domains.'}
                  </p>
                </div>
              </div>

              <div className="flex justify-end pt-2">
                <Button onClick={() => navigate('/journey/domains')}>
                  Unlock Personalized Domain Selection <ArrowRight className="h-4 w-4" />
                </Button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default InitialAssessmentPage;
