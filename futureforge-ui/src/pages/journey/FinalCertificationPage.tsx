import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  Award,
  CheckCircle2,
  Copy,
  FileDown,
  Loader2,
  Lock,
  Share2,
  ShieldCheck,
} from 'lucide-react';
import { toast } from 'sonner';
import { Button } from '@/components/ui/button';
import { getApiErrorMessage } from '@/lib/api';
import {
  emitJourneyUpdated,
  journeyApi,
  type CertificateDto,
  type FinalExamSession,
  type FinalExamSummary,
} from '@/lib/journeyApi';
import { JourneyStatusBadge } from '@/components/shared/JourneyStatusBadge';
import { QrCodeSvg } from '@/components/shared/QrCodeSvg';

export const FinalCertificationPage = () => {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [exams, setExams] = useState<FinalExamSummary[]>([]);
  const [certificate, setCertificate] = useState<CertificateDto | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [session, setSession] = useState<FinalExamSession | null>(null);
  const [answers, setAnswers] = useState<Record<number, number>>({});
  const [startingTier, setStartingTier] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [downloading, setDownloading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const list = await journeyApi.getFinalExams();
      setExams(list);
      try {
        const cert = await journeyApi.getCertificate();
        setCertificate(cert);
      } catch {
        setCertificate(null);
      }
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Complete all roadmap milestones to unlock Final Certification.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (active) void loadData();
    });
    return () => {
      active = false;
    };
  }, [loadData]);

  const handleStart = async (tier: string) => {
    setStartingTier(tier);
    try {
      const s = await journeyApi.startFinalExam(tier);
      setSession(s);
      setAnswers({});
      emitJourneyUpdated();
    } catch (err) {
      toast.error(getApiErrorMessage(err, `Could not start ${tier} exam.`));
    } finally {
      setStartingTier(null);
    }
  };

  const handleSubmit = async () => {
    if (!session) return;
    if (Object.keys(answers).length < session.questions.length) {
      toast.warning(`Please answer all ${session.questions.length} questions.`);
      return;
    }
    setSubmitting(true);
    try {
      const ordered = session.questions.map((_, idx) => answers[idx] ?? -1);
      const res = await journeyApi.submitFinalExam(session.tier, ordered);
      setSession(null);
      emitJourneyUpdated();
      if (res.passed) {
        toast.success(`${res.tier} exam passed with ${res.scorePct}%!`);
        if (res.allFinalsPassed) {
          toast.success('All 3 tiers passed! Your verified certificate and skill report are now ready.');
        }
      } else {
        toast.error(`${res.tier} score: ${res.scorePct}% (need ${res.passThreshold}%). ${res.feedback}`);
      }
      await loadData();
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Failed to submit final exam.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleDownloadPdf = async () => {
    setDownloading(true);
    try {
      const blob = await journeyApi.downloadCertificatePdf();
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `FutureForge_Certificate_${certificate?.certificateCode ?? 'verified'}.pdf`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      window.URL.revokeObjectURL(url);
      toast.success('PDF certificate downloaded.');
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Failed to download certificate PDF.'));
    } finally {
      setDownloading(false);
    }
  };

  const handleCopyVerifyLink = () => {
    if (!certificate) return;
    navigator.clipboard.writeText(certificate.verificationUrl);
    toast.success('Verification URL copied!');
  };

  const handleAddToLinkedIn = () => {
    if (!certificate) return;
    const issued = new Date(certificate.issuedAt);
    const params = new URLSearchParams({
      startTask: 'CERTIFICATION_NAME',
      name: certificate.certificationTitle,
      organizationName: 'FutureForge AI',
      issueYear: String(issued.getFullYear()),
      issueMonth: String(issued.getMonth() + 1),
      certId: certificate.certificateCode,
      certUrl: certificate.verificationUrl,
    });
    window.open(`https://www.linkedin.com/profile/add?${params.toString()}`, '_blank', 'noopener,noreferrer');
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
      </div>
    );
  }

  if (errorMsg) {
    return (
      <div className="max-w-xl mx-auto p-6 mt-12 rounded-xl border border-slate-200 bg-white text-center space-y-4">
        <div className="w-12 h-12 rounded-full bg-slate-100 mx-auto flex items-center justify-center">
          <Lock className="h-6 w-6 text-slate-500" />
        </div>
        <h2 className="text-xl font-bold text-slate-900">Final Certification Locked</h2>
        <p className="text-sm text-slate-600">{errorMsg}</p>
        <Button onClick={() => navigate('/journey/roadmap')}>
          Go to Roadmap <ArrowRight className="h-4 w-4" />
        </Button>
      </div>
    );
  }

  return (
    <div className="max-w-5xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      <div>
        <div className="flex items-center gap-2 mb-1">
          <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
            Stage 07 · 3-Tier Mastery Verification
          </span>
          <JourneyStatusBadge state={certificate ? 'CERTIFIED' : exams.some((e) => e.status === 'LOCKED') ? 'LOCKED' : 'AVAILABLE'} compact />
        </div>
        <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900">
          Final Certification Exams
        </h1>
        <p className="text-sm text-slate-600 mt-1">
          All three comprehensive tiers (Beginner, Intermediate, Advanced) are mandatory to issue your verified FutureForge AI certificate.
        </p>
      </div>

      {/* Certificate Display when issued */}
      {certificate && (
        <div className="rounded-2xl border-2 border-teal-500 bg-white p-6 sm:p-8 shadow-md space-y-6">
          <div className="flex flex-col md:flex-row justify-between gap-6 items-start">
            <div className="space-y-2 flex-1">
              <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-teal-50 border border-teal-200 text-xs font-bold text-teal-800">
                <ShieldCheck className="h-4 w-4" /> Verified Credential · HMAC-SHA256 Signed
              </div>
              <h2 className="text-2xl sm:text-3xl font-extrabold text-slate-900">
                {certificate.certificationTitle}
              </h2>
              <p className="text-base text-slate-700">
                Awarded to <strong>{certificate.studentName}</strong> · Achievement Level:{' '}
                <strong className="text-teal-700">{certificate.achievementLevel}</strong>
              </p>
              <div className="text-xs text-slate-500 space-y-0.5 pt-2 font-mono">
                <p>Certificate ID: {certificate.certificateCode}</p>
                <p>Issued: {new Date(certificate.issuedAt).toLocaleDateString()}</p>
                <p className="truncate">Signature: {certificate.signatureHash.slice(0, 32)}...</p>
              </div>
              <div className="flex flex-wrap gap-1.5 pt-2">
                {certificate.competencies.slice(0, 8).map((c) => (
                  <span key={c} className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 text-[11px] font-medium border border-slate-200">
                    {c}
                  </span>
                ))}
              </div>
            </div>

            <div className="flex flex-col items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 p-3 shrink-0">
              <QrCodeSvg value={certificate.verificationUrl} size={124} />
              <span className="text-[10px] font-semibold text-slate-600 uppercase tracking-wider">
                Scan to Verify
              </span>
            </div>
          </div>

          <div className="flex flex-wrap gap-2.5 pt-4 border-t border-slate-200">
            <Button onClick={handleDownloadPdf} disabled={downloading}>
              {downloading ? <Loader2 className="h-4 w-4 animate-spin" /> : <FileDown className="h-4 w-4" />}
              Download PDF Certificate
            </Button>
            <Button variant="outline" onClick={handleCopyVerifyLink}>
              <Copy className="h-4 w-4" /> Copy Verification Link
            </Button>
            <Button variant="outline" onClick={handleAddToLinkedIn}>
              <Share2 className="h-4 w-4" /> Add to LinkedIn
            </Button>
            <Button variant="outline" onClick={() => window.open(`/verify/${certificate.certificateCode}`, '_blank')}>
              Verify Publicly
            </Button>
            <Button variant="outline" onClick={() => navigate('/journey/skill-report')}>
              View Skill Report <ArrowRight className="h-4 w-4" />
            </Button>
          </div>
        </div>
      )}

      {/* Active Final Exam Runner */}
      {session ? (
        <div className="space-y-4">
          <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 flex flex-wrap items-center justify-between gap-2 text-xs font-semibold text-amber-900">
            <span>
              {session.tier} Final Exam — Attempt {session.attemptNumber}/{session.maxAttempts} (Pass: {session.passThreshold}%)
            </span>
            <span>{Object.keys(answers).length} / {session.questions.length} Answered</span>
          </div>

          {session.questions.map((q, idx) => (
            <div key={q.id ?? idx} className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold px-2 py-0.5 rounded bg-slate-900 text-white">Q{idx + 1}</span>
                {q.topic && <span className="text-[11px] text-slate-500">{q.topic}</span>}
              </div>
              <p className="text-sm font-medium text-slate-900">{q.question}</p>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                {q.options.map((opt, optIdx) => (
                  <button
                    key={optIdx}
                    type="button"
                    onClick={() => setAnswers((prev) => ({ ...prev, [idx]: optIdx }))}
                    className={`text-left rounded-lg border px-3 py-2 text-xs sm:text-sm transition-colors ${
                      answers[idx] === optIdx
                        ? 'border-cyan-600 bg-cyan-50 text-cyan-950 font-medium'
                        : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <span className="font-bold text-cyan-700 mr-1.5">{String.fromCharCode(65 + optIdx)}.</span>
                    {opt}
                  </button>
                ))}
              </div>
            </div>
          ))}

          <div className="flex justify-between">
            <Button variant="outline" onClick={() => setSession(null)}>Cancel</Button>
            <Button onClick={handleSubmit} disabled={submitting} size="lg">
              {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : <CheckCircle2 className="h-4 w-4" />}
              Submit {session.tier} Exam
            </Button>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {exams.map((exam) => {
            const isLocked = exam.status === 'LOCKED';
            const exhausted = !exam.passed && exam.attemptsUsed >= exam.maxAttempts;
            return (
              <div key={exam.tier} className="rounded-xl border border-slate-200 bg-white p-5 flex flex-col justify-between gap-4">
                <div className="space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-bold uppercase tracking-wider text-slate-500">
                      {exam.tier}
                    </span>
                    {exam.passed ? (
                      <CheckCircle2 className="h-5 w-5 text-emerald-600" />
                    ) : isLocked ? (
                      <Lock className="h-4 w-4 text-slate-400" />
                    ) : (
                      <Award className="h-4 w-4 text-cyan-600" />
                    )}
                  </div>
                  <h3 className="text-lg font-bold text-slate-900">
                    {exam.tier.charAt(0) + exam.tier.slice(1).toLowerCase()} Certification
                  </h3>
                  <div className="text-xs text-slate-600 space-y-1">
                    <p>Pass Threshold: <strong>{exam.passThreshold}%</strong></p>
                    <p>Attempts Used: <strong>{exam.attemptsUsed} / {exam.maxAttempts}</strong></p>
                    <p>Best Score: <strong>{exam.bestScorePct}%</strong></p>
                  </div>
                </div>

                <Button
                  className="w-full"
                  variant={exam.passed || isLocked ? 'outline' : 'default'}
                  disabled={isLocked || exam.passed || exhausted || Boolean(startingTier)}
                  onClick={() => handleStart(exam.tier)}
                >
                  {startingTier === exam.tier ? (
                    <Loader2 className="h-4 w-4 animate-spin" />
                  ) : exam.passed ? (
                    'Passed'
                  ) : isLocked ? (
                    'Locked'
                  ) : exhausted ? (
                    'Max Attempts Used'
                  ) : exam.attemptsUsed > 0 ? (
                    'Retake Exam'
                  ) : (
                    'Start Exam'
                  )}
                </Button>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default FinalCertificationPage;
