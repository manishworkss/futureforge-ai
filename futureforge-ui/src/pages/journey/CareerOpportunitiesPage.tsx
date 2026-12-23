import { useCallback, useEffect, useState } from 'react';
import {
  Briefcase,
  Building2,
  CalendarClock,
  Loader2,
  MapPin,
  ShieldCheck,
} from 'lucide-react';
import { toast } from 'sonner';
import { Button } from '@/components/ui/button';
import { getApiErrorMessage } from '@/lib/api';
import { journeyApi, type OpportunitiesDto } from '@/lib/journeyApi';

export const CareerOpportunitiesPage = () => {
  const [loading, setLoading] = useState(true);
  const [toggling, setToggling] = useState(false);
  const [data, setData] = useState<OpportunitiesDto | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await journeyApi.getOpportunities();
      setData(res);
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Could not load career opportunities.'));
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

  const handleToggleConsent = async () => {
    if (!data) return;
    const next = !data.consent.shareWithHr;
    setToggling(true);
    try {
      await journeyApi.updateConsent(next);
      toast.success(
        next
          ? 'Consent enabled — your verified certificate & skill report are now shared with matched HR partners.'
          : 'Consent revoked — HR partners can no longer view your profile.'
      );
      await load();
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Could not update consent setting.'));
    } finally {
      setToggling(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
      </div>
    );
  }

  const consented = data?.consent.shareWithHr ?? false;

  return (
    <div className="max-w-5xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      <div>
        <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
          Stage 09 · Consent-Based HR Matching
        </span>
        <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900 mt-1">
          Career Opportunities
        </h1>
        <p className="text-sm text-slate-600 mt-1">
          Share your verified certificate and AI skill report with registered HR partners and track interview invitations.
        </p>
      </div>

      {/* Consent Card */}
      <div
        className={`rounded-xl border p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
          consented ? 'border-emerald-300 bg-emerald-50/70' : 'border-slate-200 bg-white'
        }`}
      >
        <div className="flex items-start gap-3">
          <ShieldCheck className={`h-6 w-6 shrink-0 mt-0.5 ${consented ? 'text-emerald-600' : 'text-slate-400'}`} />
          <div>
            <h2 className="text-base font-bold text-slate-900">
              HR Profile Sharing: {consented ? 'Active (Opted In)' : 'Private (Off)'}
            </h2>
            <p className="text-xs text-slate-600 mt-0.5 max-w-xl">
              You control whether registered HR partners can view your verified certificate, competency report, and final assessment scores. You can revoke consent at any time.
            </p>
          </div>
        </div>
        <Button
          variant={consented ? 'outline' : 'default'}
          disabled={toggling}
          onClick={handleToggleConsent}
        >
          {toggling ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
          {consented ? 'Revoke HR Consent' : 'Opt In & Match With HR Partners'}
        </Button>
      </div>

      {/* Interview Invitations */}
      <section className="space-y-3">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 flex items-center gap-2">
          <CalendarClock className="h-4 w-4 text-cyan-600" /> Interview Invitations ({data?.invitations.length ?? 0})
        </h2>
        {!data?.invitations.length ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
            No interview invitations yet. Once certified and opted in, matched HR partners can invite you directly here.
          </div>
        ) : (
          <div className="space-y-3">
            {data.invitations.map((inv) => (
              <div key={inv.id} className="rounded-xl border border-cyan-200 bg-white p-5 space-y-1.5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h3 className="text-base font-bold text-slate-900">
                    {inv.roleTitle} · <span className="text-cyan-700">{inv.companyName}</span>
                  </h3>
                  <span className="text-[11px] font-bold uppercase px-2.5 py-0.5 rounded-full bg-cyan-50 border border-cyan-200 text-cyan-800">
                    {inv.status}
                  </span>
                </div>
                <p className="text-xs text-slate-600">
                  {inv.scheduledAt.replace('T', ' ')} · {inv.interviewMode}
                </p>
                {inv.message && <p className="text-sm text-slate-700 pt-1">{inv.message}</p>}
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Matched HR Partners */}
      <section className="space-y-3">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 flex items-center gap-2">
          <Briefcase className="h-4 w-4 text-cyan-600" /> Matched HR Partners ({data?.matchedPartners.length ?? 0})
        </h2>
        {!data?.matchedPartners.length ? (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
            {consented
              ? 'No registered HR partners matched yet. Matches appear automatically once you earn your certificate and recruiters register hiring domains.'
              : 'Opt in above to match with registered HR partners once certified.'}
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {data.matchedPartners.map((m) => (
              <div key={m.matchId} className="rounded-xl border border-slate-200 bg-white p-5 space-y-2">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <h3 className="text-base font-bold text-slate-900 flex items-center gap-1.5">
                      <Building2 className="h-4 w-4 text-cyan-600 shrink-0" />
                      {m.companyName || 'Hiring Partner'}
                    </h3>
                    <p className="text-xs text-slate-500 flex items-center gap-1 mt-0.5">
                      <MapPin className="h-3 w-3" /> {m.location || 'Remote / Hybrid'}
                    </p>
                  </div>
                  <span className="rounded-full bg-cyan-50 border border-cyan-200 px-2.5 py-0.5 text-xs font-extrabold text-cyan-800">
                    {m.matchScore}% Fit
                  </span>
                </div>
                <p className="text-xs text-slate-600">
                  <strong>Hiring Domains:</strong> {m.hiringDomains || 'General Engineering & Digital Roles'}
                </p>
                <span className="inline-block text-[11px] font-bold px-2 py-0.5 rounded bg-slate-100 text-slate-700 border border-slate-200">
                  Status: {m.status}
                </span>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};

export default CareerOpportunitiesPage;
