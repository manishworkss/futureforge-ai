import { useCallback, useEffect, useState } from 'react';
import { Award, BrainCircuit, CheckCircle2, History, Loader2, XCircle } from 'lucide-react';
import { toast } from 'sonner';
import { getApiErrorMessage } from '@/lib/api';
import { journeyApi, type AssessmentHistoryDto } from '@/lib/journeyApi';

export const AssessmentHistoryPage = () => {
  const [loading, setLoading] = useState(true);
  const [history, setHistory] = useState<AssessmentHistoryDto | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const data = await journeyApi.getAssessmentHistory();
      setHistory(data);
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Could not load assessment history.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (active) void load();
    });
    return () => {
      active = false;
    };
  }, [load]);

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
      </div>
    );
  }

  return (
    <div className="max-w-5xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      <div>
        <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
          Stage 06 · Verified Audit Trail
        </span>
        <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900 mt-1">
          Assessment History
        </h1>
        <p className="text-sm text-slate-600 mt-1">
          Permanent record of your baseline diagnostic, step-wise mastery attempts, and final certification exams.
        </p>
      </div>

      {/* Initial Assessment */}
      <section className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 flex items-center gap-2">
          <BrainCircuit className="h-4 w-4 text-cyan-600" /> Initial 30-Mark Baseline
        </h2>
        {history?.initialAssessment ? (
          <div className="flex flex-wrap items-center justify-between gap-4 rounded-lg border border-slate-200 bg-slate-50 p-4">
            <div>
              <p className="text-base font-bold text-slate-900">
                Status: {history.initialAssessment.status}
                {history.initialAssessment.assignedLevel ? ` · ${history.initialAssessment.assignedLevel}` : ''}
              </p>
              <p className="text-xs text-slate-600 mt-0.5">
                Beginner: {history.initialAssessment.beginnerScore ?? 0}/10 · Intermediate: {history.initialAssessment.intermediateScore ?? 0}/10 · Advanced: {history.initialAssessment.advancedScore ?? 0}/10
              </p>
            </div>
            <div className="text-right">
              <p className="text-2xl font-extrabold text-cyan-800 tabular-nums">
                {history.initialAssessment.totalScore ?? '—'} / {history.initialAssessment.maxScore}
              </p>
              <p className="text-[11px] text-slate-500">
                {history.initialAssessment.submittedAt ? new Date(history.initialAssessment.submittedAt).toLocaleString() : 'In progress'}
              </p>
            </div>
          </div>
        ) : (
          <p className="text-sm text-slate-500">Baseline assessment has not been taken yet.</p>
        )}
      </section>

      {/* Step Attempts */}
      <section className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 flex items-center gap-2">
          <History className="h-4 w-4 text-cyan-600" /> Milestone Mastery Attempts ({history?.stepAttempts.length ?? 0})
        </h2>
        {!history?.stepAttempts.length ? (
          <p className="text-sm text-slate-500">No milestone attempts recorded yet.</p>
        ) : (
          <div className="space-y-2.5">
            {history.stepAttempts.map((a) => (
              <div key={a.id} className="rounded-lg border border-slate-200 p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    {a.passed ? (
                      <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />
                    ) : (
                      <XCircle className="h-4 w-4 text-rose-600 shrink-0" />
                    )}
                    <p className="text-sm font-bold text-slate-900">
                      {a.stepTitle} — Attempt #{a.attemptNumber}
                    </p>
                    <span className="text-[10px] font-bold uppercase px-2 py-0.5 rounded bg-slate-100 text-slate-600">
                      {a.difficultyLevel}
                    </span>
                  </div>
                  <p className="text-xs text-slate-600">{a.aiFeedback}</p>
                  {a.weakAreas.length > 0 && (
                    <p className="text-[11px] text-rose-700">Weak areas: {a.weakAreas.join(', ')}</p>
                  )}
                </div>
                <div className="text-right shrink-0">
                  <p className={`text-lg font-extrabold tabular-nums ${a.passed ? 'text-emerald-700' : 'text-rose-700'}`}>
                    {a.scorePct}%
                  </p>
                  <p className="text-[11px] text-slate-500">
                    {Math.max(1, Math.round(a.timeTakenSeconds / 60))}m · {new Date(a.submittedAt).toLocaleDateString()}
                  </p>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Final Certification Attempts */}
      <section className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 flex items-center gap-2">
          <Award className="h-4 w-4 text-teal-600" /> Final Certification Attempts ({history?.finalAttempts.length ?? 0})
        </h2>
        {!history?.finalAttempts.length ? (
          <p className="text-sm text-slate-500">No final certification attempts recorded yet.</p>
        ) : (
          <div className="space-y-2.5">
            {history.finalAttempts.map((a) => (
              <div key={a.id} className="rounded-lg border border-slate-200 p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div className="space-y-1">
                  <p className="text-sm font-bold text-slate-900">
                    {a.tier} Certification Exam — Attempt #{a.attemptNumber}
                  </p>
                  <p className="text-xs text-slate-600">{a.aiFeedback}</p>
                </div>
                <div className="text-right shrink-0">
                  <p className={`text-lg font-extrabold tabular-nums ${a.passed ? 'text-emerald-700' : 'text-rose-700'}`}>
                    {a.scorePct}%
                  </p>
                  <p className="text-[11px] text-slate-500">{new Date(a.submittedAt).toLocaleDateString()}</p>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};

export default AssessmentHistoryPage;
