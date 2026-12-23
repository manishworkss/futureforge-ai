import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  Award,
  BarChart3,
  CheckCircle2,
  Loader2,
  Lock,
  Sparkles,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { getApiErrorMessage } from '@/lib/api';
import { journeyApi, type SkillReportDto } from '@/lib/journeyApi';

export const SkillReportPage = () => {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [report, setReport] = useState<SkillReportDto | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await journeyApi.getSkillReport();
      setReport(data);
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Pass all 3 Final Certification exams to generate your verified skill report.'));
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

  if (errorMsg || !report) {
    return (
      <div className="max-w-xl mx-auto p-6 mt-12 rounded-xl border border-slate-200 bg-white text-center space-y-4">
        <div className="w-12 h-12 rounded-full bg-slate-100 mx-auto flex items-center justify-center">
          <Lock className="h-6 w-6 text-slate-500" />
        </div>
        <h2 className="text-xl font-bold text-slate-900">Skill Report Locked</h2>
        <p className="text-sm text-slate-600">{errorMsg}</p>
        <Button onClick={() => navigate('/journey/final-certification')}>
          Go to Final Certification <ArrowRight className="h-4 w-4" />
        </Button>
      </div>
    );
  }

  return (
    <div className="max-w-5xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
            Stage 08 · Verified Performance Evidence
          </span>
          <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900 mt-1">
            AI Skill & Performance Report
          </h1>
          <p className="text-sm text-slate-600 mt-1">
            Every metric below is backed by real database assessment records for <strong>{report.studentName}</strong>.
          </p>
        </div>
        <Button onClick={() => navigate('/journey/opportunities')}>
          Career Opportunities <ArrowRight className="h-4 w-4" />
        </Button>
      </div>

      {/* Real DB-backed Metrics */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Initial Baseline</p>
          <p className="text-xl font-extrabold text-slate-900 mt-1">{report.initialScore || 'N/A'}</p>
          <p className="text-xs text-slate-500">{report.initialLevel}</p>
        </div>
        <div className="rounded-xl border border-teal-200 bg-teal-50 p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-teal-800">Final Standing</p>
          <p className="text-xl font-extrabold text-teal-900 mt-1">{report.finalLevel}</p>
          <p className="text-xs text-teal-700">{report.domain}</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Avg Milestone Score</p>
          <p className="text-xl font-extrabold text-slate-900 mt-1 tabular-nums">{report.averageStepScorePct ?? 0}%</p>
          <p className="text-xs text-slate-500">{report.completedMilestones ?? 0} milestones · {report.totalStepAttempts ?? 0} attempts</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Certificate ID</p>
          <p className="text-sm font-mono font-bold text-cyan-800 mt-1 break-all">{report.certificateCode}</p>
          <p className="text-xs text-emerald-700 flex items-center gap-1 mt-1">
            <CheckCircle2 className="h-3 w-3" /> Verified
          </p>
        </div>
      </div>

      {/* Final Exam Tier Breakdown */}
      {report.finalExamScores && (
        <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
          <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 flex items-center gap-2">
            <BarChart3 className="h-4 w-4 text-cyan-600" /> Final Certification Tier Scores
          </h2>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            {Object.entries(report.finalExamScores).map(([tier, score]) => (
              <div key={tier} className="rounded-lg border border-slate-200 bg-slate-50 p-4 flex items-center justify-between">
                <span className="text-xs font-bold uppercase text-slate-600">{tier}</span>
                <span className="text-xl font-extrabold text-emerald-700 tabular-nums">{score}%</span>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* AI Narrative */}
      {report.aiNarrative && (
        <div className="rounded-xl border border-slate-200 bg-white p-6 space-y-4">
          <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
            <Sparkles className="h-5 w-5 text-cyan-600" /> Executive Performance Summary
          </h2>
          {report.aiNarrative.professionalSummary && (
            <p className="text-sm text-slate-700 leading-relaxed">{report.aiNarrative.professionalSummary}</p>
          )}
          {report.aiNarrative.jobReadinessEvaluation && (
            <div className="rounded-lg border border-cyan-200 bg-cyan-50/60 p-4">
              <p className="text-xs font-bold uppercase tracking-wider text-cyan-800 mb-1">Job Readiness Evaluation</p>
              <p className="text-sm text-cyan-950">{report.aiNarrative.jobReadinessEvaluation}</p>
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {(report.aiNarrative.recommendedJobRoles ?? []).length > 0 && (
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 space-y-2">
                <p className="text-xs font-bold uppercase tracking-wider text-slate-600 flex items-center gap-1.5">
                  <Award className="h-3.5 w-3.5 text-cyan-600" /> Recommended Job Roles
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {report.aiNarrative.recommendedJobRoles?.map((role) => (
                    <span key={role} className="px-2.5 py-1 rounded bg-white border border-slate-200 text-xs font-semibold text-slate-800">
                      {role}
                    </span>
                  ))}
                </div>
              </div>
            )}
            {(report.aiNarrative.remainingWeaknesses ?? []).length > 0 && (
              <div className="rounded-lg border border-amber-200 bg-amber-50/60 p-4 space-y-2">
                <p className="text-xs font-bold uppercase tracking-wider text-amber-800">Growth Opportunities</p>
                <ul className="list-disc pl-4 text-xs text-amber-950 space-y-1">
                  {report.aiNarrative.remainingWeaknesses?.map((w, i) => <li key={i}>{w}</li>)}
                </ul>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Verified Competencies */}
      {(report.verifiedSkills ?? []).length > 0 && (
        <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
          <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">Verified Competencies</h2>
          <div className="flex flex-wrap gap-2">
            {report.verifiedSkills?.map((s) => (
              <span key={s} className="px-3 py-1 rounded-full bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-800">
                {s}
              </span>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};

export default SkillReportPage;
