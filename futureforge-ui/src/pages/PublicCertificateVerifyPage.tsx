import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { CheckCircle2, Loader2, ShieldAlert, ShieldCheck } from 'lucide-react';
import { journeyApi, type CertificateDto } from '@/lib/journeyApi';
import { QrCodeSvg } from '@/components/shared/QrCodeSvg';
import { Button } from '@/components/ui/button';

export const PublicCertificateVerifyPage = () => {
  const { certificateCode = '' } = useParams();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [cert, setCert] = useState<CertificateDto | null>(null);
  const [notFound, setNotFound] = useState(false);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (!active) return;
      setLoading(true);
      setNotFound(false);
    });
    journeyApi
      .verifyCertificatePublic(certificateCode)
      .then((data) => {
        if (active) setCert(data);
      })
      .catch(() => {
        if (active) setNotFound(true);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [certificateCode]);

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col items-center justify-center p-4 sm:p-8 font-sans">
      <div className="mb-6 flex items-center gap-2.5">
        <img src="/logo.png" alt="FutureForge AI" className="h-9 w-9 rounded-xl border border-slate-200 bg-white" />
        <span className="text-lg font-bold text-slate-900">
          FutureForge <span className="text-cyan-600">AI</span> Verification
        </span>
      </div>

      {loading ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-10 flex items-center gap-3 text-slate-600">
          <Loader2 className="h-5 w-5 animate-spin text-cyan-600" />
          <span>Verifying credential signature...</span>
        </div>
      ) : notFound || !cert ? (
        <div className="max-w-lg w-full rounded-2xl border border-rose-200 bg-white p-8 text-center space-y-4 shadow-sm">
          <ShieldAlert className="h-12 w-12 text-rose-500 mx-auto" />
          <h1 className="text-xl font-bold text-slate-900">Certificate Not Found</h1>
          <p className="text-sm text-slate-600">
            No valid FutureForge AI credential matched code <span className="font-mono font-semibold">{certificateCode}</span>.
          </p>
          <Button variant="outline" onClick={() => navigate('/')}>
            Return to Home
          </Button>
        </div>
      ) : (
        <div className="max-w-3xl w-full rounded-2xl border-2 border-teal-500 bg-white p-6 sm:p-8 shadow-lg space-y-6">
          <div className="flex flex-col sm:flex-row justify-between gap-6 items-start">
            <div className="space-y-2 flex-1">
              <div className="inline-flex items-center gap-1.5 rounded-full bg-emerald-50 border border-emerald-200 px-3 py-1 text-xs font-bold text-emerald-800">
                <ShieldCheck className="h-4 w-4" /> Authentic FutureForge AI Credential
              </div>
              <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-900">
                {cert.certificationTitle}
              </h1>
              <p className="text-base text-slate-700">
                Issued to <strong>{cert.studentName}</strong>
              </p>
              <p className="text-sm text-slate-600">
                Domain: <strong>{cert.domainName}</strong> · Level: <strong className="text-teal-700">{cert.achievementLevel}</strong>
              </p>
            </div>
            <div className="flex flex-col items-center gap-1.5 rounded-xl border border-slate-200 bg-slate-50 p-3 shrink-0">
              <QrCodeSvg value={cert.verificationUrl} size={116} />
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500">
                Verified QR
              </span>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs font-mono bg-slate-50 border border-slate-200 rounded-xl p-4">
            <div>
              <p className="text-slate-400 uppercase font-sans font-bold tracking-wider mb-0.5">Certificate ID</p>
              <p className="text-slate-900 font-semibold">{cert.certificateCode}</p>
            </div>
            <div>
              <p className="text-slate-400 uppercase font-sans font-bold tracking-wider mb-0.5">Issued Date</p>
              <p className="text-slate-900 font-semibold">{new Date(cert.issuedAt).toLocaleDateString()}</p>
            </div>
            <div className="sm:col-span-2">
              <p className="text-slate-400 uppercase font-sans font-bold tracking-wider mb-0.5">HMAC-SHA256 Digital Signature</p>
              <p className="text-slate-700 break-all">{cert.signatureHash}</p>
            </div>
          </div>

          {(cert.competencies ?? []).length > 0 && (
            <div className="space-y-2">
              <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Verified Competencies</p>
              <div className="flex flex-wrap gap-2">
                {cert.competencies.map((c) => (
                  <span key={c} className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-teal-50 border border-teal-200 text-xs font-semibold text-teal-800">
                    <CheckCircle2 className="h-3 w-3" /> {c}
                  </span>
                ))}
              </div>
            </div>
          )}

          <div className="flex justify-between items-center pt-3 border-t border-slate-200">
            <span className="text-xs text-slate-500">Verified directly against FutureForge AI registry.</span>
            <Button variant="outline" size="sm" onClick={() => navigate('/')}>
              Visit FutureForge AI
            </Button>
          </div>
        </div>
      )}
    </div>
  );
};

export default PublicCertificateVerifyPage;
