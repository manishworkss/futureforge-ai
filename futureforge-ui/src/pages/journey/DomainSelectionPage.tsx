import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  CheckCircle2,
  Compass,
  Loader2,
  Lock,
  Plus,
  RefreshCw,
  Sparkles,
} from 'lucide-react';
import { toast } from 'sonner';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { getApiErrorMessage } from '@/lib/api';
import {
  emitJourneyUpdated,
  journeyApi,
  type DomainOption,
} from '@/lib/journeyApi';
import { JourneyStatusBadge } from '@/components/shared/JourneyStatusBadge';

export const DomainSelectionPage = () => {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [lockedMessage, setLockedMessage] = useState<string | null>(null);
  const [recommendations, setRecommendations] = useState<DomainOption[]>([]);
  const [selected, setSelected] = useState<DomainOption | null>(null);
  const [generating, setGenerating] = useState(false);
  const [selectingDomain, setSelectingDomain] = useState<string | null>(null);
  const [customDomain, setCustomDomain] = useState('');

  const loadState = useCallback(async () => {
    setLoading(true);
    setLockedMessage(null);
    try {
      const data = await journeyApi.getDomains();
      setRecommendations(data.recommendations ?? []);
      setSelected(data.selectedDomain ?? null);
    } catch (err: unknown) {
      const status = (err as { response?: { status?: number } })?.response?.status;
      if (status === 403) {
        setLockedMessage(getApiErrorMessage(err, 'Complete the Initial 30-Mark Assessment first.'));
      } else {
        toast.error(getApiErrorMessage(err, 'Could not load domain recommendations.'));
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (active) void loadState();
    });
    return () => {
      active = false;
    };
  }, [loadState]);

  const handleGenerate = async () => {
    setGenerating(true);
    try {
      const recs = await journeyApi.recommendDomains();
      setRecommendations(recs);
      toast.success(`Generated ${recs.length} personalized career domain recommendations.`);
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Failed to generate recommendations.'));
    } finally {
      setGenerating(false);
    }
  };

  const handleSelect = async (domainName: string, isCustom: boolean) => {
    if (!domainName.trim()) {
      toast.warning('Enter a target domain name.');
      return;
    }
    setSelectingDomain(domainName);
    try {
      await journeyApi.selectDomain(domainName.trim(), isCustom);
      emitJourneyUpdated();
      toast.success(`Domain "${domainName.trim()}" locked in! Personalized roadmap generated.`);
      navigate('/journey/roadmap');
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'Failed to generate personalized roadmap.'));
    } finally {
      setSelectingDomain(null);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[60vh]">
        <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
      </div>
    );
  }

  if (lockedMessage) {
    return (
      <div className="max-w-xl mx-auto p-6 mt-12 rounded-xl border border-slate-200 bg-white text-center space-y-4">
        <div className="w-12 h-12 rounded-full bg-slate-100 mx-auto flex items-center justify-center">
          <Lock className="h-6 w-6 text-slate-500" />
        </div>
        <h2 className="text-xl font-bold text-slate-900">Domain Selection Locked</h2>
        <p className="text-sm text-slate-600">{lockedMessage}</p>
        <Button onClick={() => navigate('/journey/initial-assessment')}>
          Go to Initial Assessment <ArrowRight className="h-4 w-4" />
        </Button>
      </div>
    );
  }

  return (
    <div className="max-w-6xl mx-auto p-4 sm:p-6 lg:p-8 space-y-6 pb-20">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 mb-1">
            <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
              Stage 03 · Career Alignment
            </span>
            <JourneyStatusBadge state={selected ? 'COMPLETED' : 'AVAILABLE'} compact />
          </div>
          <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900">
            AI Domain Selection
          </h1>
          <p className="text-sm text-slate-600 mt-1">
            Personalized technical and non-technical domain matches based on your profile and baseline assessment score.
          </p>
        </div>

        <Button variant="outline" onClick={handleGenerate} disabled={generating || Boolean(selectingDomain)}>
          {generating ? <Loader2 className="h-4 w-4 animate-spin" /> : <RefreshCw className="h-4 w-4" />}
          {recommendations.length > 0 ? 'Regenerate Matches' : 'Generate AI Recommendations'}
        </Button>
      </div>

      {selected && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50/70 p-4 flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2.5 text-sm text-emerald-900">
            <CheckCircle2 className="h-5 w-5 text-emerald-600 shrink-0" />
            <span>
              Active domain: <strong>{selected.domainName}</strong>
              {selected.isCustom ? ' (Custom Domain)' : ''} · Starting Level: <strong>{selected.recommendedStartLevel}</strong>
            </span>
          </div>
          <Button size="sm" onClick={() => navigate('/journey/roadmap')}>
            Open Roadmap <ArrowRight className="h-4 w-4" />
          </Button>
        </div>
      )}

      {/* AI Recommendations Grid */}
      {recommendations.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center space-y-4">
          <Compass className="h-10 w-10 text-cyan-600 mx-auto" />
          <div>
            <h2 className="text-lg font-bold text-slate-900">Ready to Discover Your Best-Fit Domains</h2>
            <p className="text-sm text-slate-600 mt-1 max-w-lg mx-auto">
              Let FutureForge AI analyze your baseline score, declared skills, interests, and objectives to rank 4 personalized career trajectories.
            </p>
          </div>
          <Button onClick={handleGenerate} disabled={generating} size="lg">
            {generating ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" /> Analyzing Profile & Assessment...
              </>
            ) : (
              <>
                <Sparkles className="h-4 w-4" /> Generate 4 Domain Recommendations
              </>
            )}
          </Button>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          {recommendations.map((d, idx) => {
            const isPicking = selectingDomain === d.domainName;
            const isChosen = selected?.domainName?.toLowerCase() === d.domainName.toLowerCase();
            return (
              <div
                key={`${d.domainName}-${idx}`}
                className={`rounded-xl border bg-white p-5 flex flex-col justify-between gap-4 transition-shadow hover:shadow-md ${
                  isChosen ? 'border-emerald-400 ring-1 ring-emerald-200' : 'border-slate-200'
                }`}
              >
                <div className="space-y-3">
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <h3 className="text-lg font-bold text-slate-900">{d.domainName}</h3>
                      <p className="text-xs font-medium text-slate-500 mt-0.5">
                        {d.estimatedDuration} · Start: {d.recommendedStartLevel}
                      </p>
                    </div>
                    <span className="shrink-0 rounded-full bg-cyan-50 border border-cyan-200 px-3 py-1 text-sm font-extrabold text-cyan-800 tabular-nums">
                      {d.compatibilityScore}% Match
                    </span>
                  </div>

                  <p className="text-sm text-slate-700 leading-relaxed">{d.description}</p>
                  <p className="text-xs text-slate-600 bg-slate-50 rounded-lg border border-slate-100 p-3">
                    <strong className="text-slate-800">Why it fits:</strong> {d.compatibilityExplanation || d.reason}
                  </p>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                    <div>
                      <p className="font-bold uppercase tracking-wider text-emerald-700 mb-1">Matching Skills</p>
                      <div className="flex flex-wrap gap-1.5">
                        {(d.matchingSkills ?? []).length > 0 ? (
                          d.matchingSkills.map((s) => (
                            <span key={s} className="px-2 py-0.5 rounded bg-emerald-50 border border-emerald-200 text-emerald-800 font-medium">
                              {s}
                            </span>
                          ))
                        ) : (
                          <span className="text-slate-400">Transferable fundamentals</span>
                        )}
                      </div>
                    </div>
                    <div>
                      <p className="font-bold uppercase tracking-wider text-amber-700 mb-1">Missing Skills</p>
                      <div className="flex flex-wrap gap-1.5">
                        {(d.missingSkills ?? []).map((s) => (
                          <span key={s} className="px-2 py-0.5 rounded bg-amber-50 border border-amber-200 text-amber-900 font-medium">
                            {s}
                          </span>
                        ))}
                      </div>
                    </div>
                  </div>

                  {(d.careerOpportunities ?? []).length > 0 && (
                    <div className="text-xs text-slate-600">
                      <strong className="text-slate-800">Target Roles:</strong> {d.careerOpportunities.join(' · ')}
                    </div>
                  )}
                </div>

                <Button
                  className="w-full"
                  variant={isChosen ? 'outline' : 'default'}
                  disabled={Boolean(selectingDomain)}
                  onClick={() => handleSelect(d.domainName, false)}
                >
                  {isPicking ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" /> Generating Roadmap...
                    </>
                  ) : isChosen ? (
                    'Regenerate Roadmap for This Domain'
                  ) : (
                    <>
                      Select & Build Personalized Roadmap <ArrowRight className="h-4 w-4" />
                    </>
                  )}
                </Button>
              </div>
            );
          })}
        </div>
      )}

      {/* Custom Domain Option */}
      <div className="rounded-xl border border-slate-200 bg-white p-6 space-y-3">
        <div>
          <h2 className="text-base font-bold text-slate-900">Choose a Custom Domain</h2>
          <p className="text-xs text-slate-600 mt-0.5">
            Enter any technical or non-technical career goal (e.g., Java Backend Engineer, Product Management, UI/UX Design, Digital Marketing, Financial Analyst). AI will evaluate prerequisite gaps and construct a bespoke mastery roadmap.
          </p>
        </div>
        <form
          className="flex flex-col sm:flex-row gap-3"
          onSubmit={(e) => {
            e.preventDefault();
            handleSelect(customDomain, true);
          }}
        >
          <Input
            placeholder="e.g. Cloud Security Architect or Business Analyst"
            value={customDomain}
            onChange={(e) => setCustomDomain(e.target.value)}
            disabled={Boolean(selectingDomain)}
            className="flex-1"
          />
          <Button type="submit" variant="outline" disabled={Boolean(selectingDomain) || !customDomain.trim()}>
            {selectingDomain === customDomain.trim() && customDomain.trim() ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" /> Analyzing...
              </>
            ) : (
              <>
                <Plus className="h-4 w-4" /> Analyze & Generate Roadmap
              </>
            )}
          </Button>
        </form>
      </div>
    </div>
  );
};

export default DomainSelectionPage;
