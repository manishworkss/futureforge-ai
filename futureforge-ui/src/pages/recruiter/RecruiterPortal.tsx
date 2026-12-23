import React, { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  Briefcase,
  Building2,
  CalendarClock,
  LayoutDashboard,
  LogOut,
  Plus,
  Trash2,
  Save,
  Pencil,
  ShieldCheck,
  Loader2,
  MapPin,
  Globe,
  Users,
  X,
  Award,
  CheckCircle2,
  ExternalLink,
  Send,
} from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { getApiErrorMessage } from '@/lib/api'
import recruiterApi, {
  clearRecruiterAuthTokens,
  getRecruiterAccessToken,
} from '@/lib/recruiterApi'

type Tab = 'overview' | 'company' | 'jobs' | 'verified' | 'interviews';

interface VerifiedCandidate {
  matchId: number;
  studentName: string;
  studentEmail: string;
  domainName: string;
  certificationTitle: string;
  achievementLevel: string;
  certificateCode: string;
  verificationUrl: string;
  issuedAt: string;
  matchScore: number;
  status: string;
  matchedSkills: string[];
  competencies: string[];
  finalExamScores: Record<string, number>;
  initialLevel?: string;
  initialScore?: string;
  averageStepScorePct?: number;
  completedMilestones?: number;
  summary?: string;
  jobReadiness?: string;
}

interface RecruiterProfile {
  companyName: string;
  designation: string;
  companyWebsite: string;
  companySize: string;
  location: string;
  hiringDomains: string;
}

interface RecruiterJob {
  id: number;
  title: string;
  domain: string;
  location: string;
  employmentType: string;
  status: string;
  createdAt: string;
}

interface RecruiterInterview {
  id: number;
  candidateName: string;
  candidateEmail: string;
  targetRole: string;
  scheduledAt: string;
  interviewMode: string;
  status: string;
  notes: string;
}

const emptyProfile: RecruiterProfile = {
  companyName: '',
  designation: '',
  companyWebsite: '',
  companySize: '',
  location: '',
  hiringDomains: '',
};

/**
 * Fully isolated Recruiter Portal Workspace.
 * Uses dedicated `recruiterApi` tokens (`recruiterAccessToken`),
 * dedicated `Role.RECRUITER` endpoints (`/api/recruiter/**`), and
 * dedicated `recruiter_*` DB tables — zero data sync with Student Workspace.
 */
export const RecruiterPortal = () => {
  const navigate = useNavigate();
  const [tab, setTab] = useState<Tab>('overview');
  const [isLoading, setIsLoading] = useState(true);
  const [recruiterName, setRecruiterName] = useState('');
  const [recruiterEmail, setRecruiterEmail] = useState('');

  const [profile, setProfile] = useState<RecruiterProfile>(emptyProfile);
  const [savedProfile, setSavedProfile] = useState<RecruiterProfile>(emptyProfile);
  const [isEditingProfile, setIsEditingProfile] = useState(false);
  const [isSavingProfile, setIsSavingProfile] = useState(false);

  const [jobs, setJobs] = useState<RecruiterJob[]>([]);
  const [jobForm, setJobForm] = useState({
    title: '',
    domain: '',
    location: '',
    employmentType: 'Full-Time',
  });
  const [isPostingJob, setIsPostingJob] = useState(false);

  const [interviews, setInterviews] = useState<RecruiterInterview[]>([]);
  const [verifiedCandidates, setVerifiedCandidates] = useState<VerifiedCandidate[]>([]);
  const [invitingMatchId, setInvitingMatchId] = useState<number | null>(null);
  const [candidateInviteForm, setCandidateInviteForm] = useState({
    roleTitle: '',
    scheduledAt: '',
    interviewMode: 'Technical Video Interview',
    message: '',
  });
  const [isSendingInvite, setIsSendingInvite] = useState(false);
  const [interviewForm, setInterviewForm] = useState({
    candidateName: '',
    candidateEmail: '',
    targetRole: '',
    scheduledAt: '',
    interviewMode: 'Technical Video Interview',
    notes: '',
  });
  const [isScheduling, setIsScheduling] = useState(false);

  const loadAll = useCallback(async () => {
    setIsLoading(true);
    try {
      const [meRes, profileRes, jobsRes, intRes, candRes] = await Promise.all([
        recruiterApi.get('/api/auth/me'),
        recruiterApi.get('/api/recruiter/profile'),
        recruiterApi.get('/api/recruiter/jobs'),
        recruiterApi.get('/api/recruiter/interviews'),
        recruiterApi.get('/api/recruiter/verified-candidates').catch(() => ({ data: { data: [] } })),
      ]);

      const me = meRes.data?.data;
      if (me?.role && me.role !== 'RECRUITER') {
        clearRecruiterAuthTokens();
        navigate('/auth/login?portal=recruiter', { replace: true });
        return;
      }
      setRecruiterName(me?.fullName || '');
      setRecruiterEmail(me?.email || '');

      const p = profileRes.data?.data || emptyProfile;
      const normalized: RecruiterProfile = {
        companyName: p.companyName || '',
        designation: p.designation || '',
        companyWebsite: p.companyWebsite || '',
        companySize: p.companySize || '',
        location: p.location || '',
        hiringDomains: p.hiringDomains || '',
      };
      setProfile(normalized);
      setSavedProfile(normalized);
      setIsEditingProfile(!normalized.companyName || !normalized.designation);

      setJobs(jobsRes.data?.data || []);
      setInterviews(intRes.data?.data || []);
      setVerifiedCandidates(candRes.data?.data || []);
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to load recruiter workspace'));
    } finally {
      setIsLoading(false);
    }
  }, [navigate]);

  useEffect(() => {
    if (!getRecruiterAccessToken()) {
      navigate('/auth/login?portal=recruiter', { replace: true });
      return;
    }
    let active = true;
    queueMicrotask(() => {
      if (active) void loadAll();
    });
    return () => {
      active = false;
    };
  }, [loadAll, navigate]);

  const handleLogout = async () => {
    try {
      const refreshToken = localStorage.getItem('recruiterRefreshToken');
      await recruiterApi.post('/api/auth/logout', refreshToken ? { refreshToken } : {});
    } catch {
      // Clear local session regardless
    } finally {
      clearRecruiterAuthTokens();
      navigate('/recruiter-portal', { replace: true });
    }
  };

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSavingProfile(true);
    try {
      const res = await recruiterApi.put('/api/recruiter/profile', profile);
      const updated = res.data?.data || profile;
      const normalized: RecruiterProfile = {
        companyName: updated.companyName || '',
        designation: updated.designation || '',
        companyWebsite: updated.companyWebsite || '',
        companySize: updated.companySize || '',
        location: updated.location || '',
        hiringDomains: updated.hiringDomains || '',
      };
      setProfile(normalized);
      setSavedProfile(normalized);
      setIsEditingProfile(false);
      toast.success('Company profile saved.');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to save company profile'));
    } finally {
      setIsSavingProfile(false);
    }
  };

  const handlePostJob = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsPostingJob(true);
    try {
      const res = await recruiterApi.post('/api/recruiter/jobs', jobForm);
      const created = res.data?.data;
      if (created) setJobs((prev) => [created, ...prev]);
      setJobForm({ title: '', domain: '', location: '', employmentType: 'Full-Time' });
      toast.success('Open role posted.');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to post role'));
    } finally {
      setIsPostingJob(false);
    }
  };

  const handleDeleteJob = async (id: number) => {
    try {
      await recruiterApi.delete(`/api/recruiter/jobs/${id}`);
      setJobs((prev) => prev.filter((j) => j.id !== id));
      toast.success('Role removed.');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to remove role'));
    }
  };

  const handleScheduleInterview = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsScheduling(true);
    try {
      const res = await recruiterApi.post('/api/recruiter/interviews', interviewForm);
      const created = res.data?.data;
      if (created) setInterviews((prev) => [created, ...prev]);
      setInterviewForm({
        candidateName: '',
        candidateEmail: '',
        targetRole: '',
        scheduledAt: '',
        interviewMode: 'Technical Video Interview',
        notes: '',
      });
      toast.success('Interview scheduled.');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to schedule interview'));
    } finally {
      setIsScheduling(false);
    }
  };

  const handleDeleteInterview = async (id: number) => {
    try {
      await recruiterApi.delete(`/api/recruiter/interviews/${id}`);
      setInterviews((prev) => prev.filter((i) => i.id !== id));
      toast.success('Interview removed.');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to remove interview'));
    }
  };

  const handleShortlist = async (matchId: number) => {
    try {
      await recruiterApi.post(`/api/recruiter/verified-candidates/${matchId}/shortlist`);
      setVerifiedCandidates((prev) =>
        prev.map((c) => (c.matchId === matchId ? { ...c, status: 'SHORTLISTED' } : c))
      );
      toast.success('Candidate shortlisted.');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to shortlist candidate'));
    }
  };

  const handleSendCandidateInvite = async (e: React.FormEvent, matchId: number) => {
    e.preventDefault();
    setIsSendingInvite(true);
    try {
      await recruiterApi.post(`/api/recruiter/verified-candidates/${matchId}/invite`, candidateInviteForm);
      setVerifiedCandidates((prev) =>
        prev.map((c) => (c.matchId === matchId ? { ...c, status: 'INTERVIEW_SENT' } : c))
      );
      setInvitingMatchId(null);
      setCandidateInviteForm({ roleTitle: '', scheduledAt: '', interviewMode: 'Technical Video Interview', message: '' });
      toast.success('Interview invitation sent to student workspace.');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to send invitation'));
    } finally {
      setIsSendingInvite(false);
    }
  };

  const navItems: { id: Tab; label: string; icon: typeof LayoutDashboard }[] = [
    { id: 'overview', label: 'Overview', icon: LayoutDashboard },
    { id: 'company', label: 'Company Profile', icon: Building2 },
    { id: 'jobs', label: 'Open Roles', icon: Briefcase },
    { id: 'verified', label: 'Verified Candidates', icon: Award },
    { id: 'interviews', label: 'Interviews', icon: CalendarClock },
  ];

  const isCompanyComplete = Boolean(savedProfile.companyName && savedProfile.designation);

  return (
    <div className="fixed inset-0 flex w-full overflow-clip bg-slate-50 text-slate-900 font-sans">
      {/* Dedicated Recruiter Sidebar */}
      <aside className="hidden md:flex w-64 shrink-0 flex-col border-r border-slate-200 bg-white">
        <div className="h-16 px-5 border-b border-slate-200 flex items-center gap-2.5 shrink-0">
          <Link to="/" className="flex items-center gap-2.5">
            <img src="/logo.png" alt="FutureForge AI" className="h-8 w-8 rounded-lg object-cover border border-slate-100" />
            <div className="leading-tight">
              <p className="text-sm font-bold text-slate-900">FutureForge</p>
              <p className="text-[10px] font-bold uppercase tracking-wider text-cyan-700">Recruiter Portal</p>
            </div>
          </Link>
        </div>

        <nav className="flex-1 p-3 space-y-1 overflow-y-auto">
          <div className="px-3 py-2 text-[11px] font-bold uppercase tracking-wider text-slate-400">
            Recruiter Workspace
          </div>
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = tab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setTab(item.id)}
                className={`w-full flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                  active
                    ? 'bg-cyan-50 text-cyan-800 border border-cyan-200'
                    : 'text-slate-600 border border-transparent hover:bg-slate-100 hover:text-slate-900'
                }`}
              >
                <Icon className={`h-4 w-4 shrink-0 ${active ? 'text-cyan-700' : 'text-slate-400'}`} />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-3 border-t border-slate-200 bg-slate-50 shrink-0">
          <button
            type="button"
            onClick={handleLogout}
            className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium text-slate-600 hover:bg-red-50 hover:text-red-600 transition-colors"
          >
            <LogOut className="h-4 w-4 shrink-0" />
            <span>Logout</span>
          </button>
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex-1 flex flex-col min-w-0 min-h-0 h-full">
        <header className="h-16 shrink-0 border-b border-slate-200 bg-white px-4 sm:px-8 flex items-center justify-between gap-4">
          <div className="flex items-center gap-2 min-w-0">
            <span className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs font-semibold text-slate-700 shrink-0">
              <ShieldCheck className="h-3.5 w-3.5 text-emerald-600" /> Isolated Session
            </span>
            {savedProfile.companyName && (
              <span className="hidden sm:inline text-sm font-semibold text-slate-700 truncate">
                · {savedProfile.companyName}
              </span>
            )}
          </div>
          <div className="flex items-center gap-3 shrink-0">
            <div className="hidden sm:block text-right leading-tight">
              <p className="text-xs font-bold text-slate-900">{recruiterName || 'Recruiter'}</p>
              <p className="text-[11px] text-slate-500">{recruiterEmail}</p>
            </div>
            <Button variant="outline" size="sm" onClick={handleLogout} className="md:hidden">
              <LogOut className="h-4 w-4" />
            </Button>
          </div>
        </header>

        {/* Mobile Tab Bar */}
        <div className="md:hidden flex gap-1 overflow-x-auto border-b border-slate-200 bg-white px-2 py-2 shrink-0">
          {navItems.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setTab(item.id)}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap ${
                tab === item.id ? 'bg-cyan-600 text-white' : 'text-slate-600 bg-slate-100'
              }`}
            >
              {item.label}
            </button>
          ))}
        </div>

        <main className="flex-1 min-h-0 overflow-y-auto p-4 sm:p-6 lg:p-8">
          {isLoading ? (
            <div className="flex items-center justify-center min-h-[50vh]">
              <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
            </div>
          ) : (
            <div className="max-w-5xl mx-auto space-y-6 pb-10">
              {tab === 'overview' && (
                <>
                  <div>
                    <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
                      Separate Recruiter Environment
                    </span>
                    <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900 mt-1">
                      Recruiter Overview
                    </h1>
                    <p className="text-sm text-slate-600 mt-1">
                      Your company profile, job requisitions, and interview schedule are stored separately from student data.
                    </p>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                    <div className="rounded-xl border border-slate-200 bg-white p-5">
                      <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Company Profile</p>
                      <p className="text-2xl font-extrabold text-slate-900 mt-2">
                        {isCompanyComplete ? 'Active' : 'Setup Pending'}
                      </p>
                      <button type="button" onClick={() => setTab('company')} className="text-xs font-semibold text-cyan-700 hover:underline mt-2">
                        {isCompanyComplete ? 'View / Edit →' : 'Complete Setup →'}
                      </button>
                    </div>
                    <div className="rounded-xl border border-slate-200 bg-white p-5">
                      <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Open Roles</p>
                      <p className="text-2xl font-extrabold text-cyan-700 mt-2 tabular-nums">{jobs.length}</p>
                      <button type="button" onClick={() => setTab('jobs')} className="text-xs font-semibold text-cyan-700 hover:underline mt-2">
                        Manage Roles →
                      </button>
                    </div>
                    <div className="rounded-xl border border-slate-200 bg-white p-5">
                      <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Verified Matches</p>
                      <p className="text-2xl font-extrabold text-teal-700 mt-2 tabular-nums">{verifiedCandidates.length}</p>
                      <button type="button" onClick={() => setTab('verified')} className="text-xs font-semibold text-cyan-700 hover:underline mt-2">
                        Review Candidates →
                      </button>
                    </div>
                    <div className="rounded-xl border border-slate-200 bg-white p-5">
                      <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Scheduled Interviews</p>
                      <p className="text-2xl font-extrabold text-cyan-700 mt-2 tabular-nums">{interviews.length}</p>
                      <button type="button" onClick={() => setTab('interviews')} className="text-xs font-semibold text-cyan-700 hover:underline mt-2">
                        View Schedule →
                      </button>
                    </div>
                  </div>
                </>
              )}

              {tab === 'company' && (
                <>
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div>
                      <h1 className="text-2xl font-bold tracking-tight text-slate-900">Company Profile</h1>
                      <p className="text-sm text-slate-600 mt-0.5">
                        Isolated recruiter organization details stored in `recruiter_profiles`.
                      </p>
                    </div>
                    {isCompanyComplete && !isEditingProfile && (
                      <Button variant="outline" onClick={() => setIsEditingProfile(true)}>
                        <Pencil className="h-4 w-4" /> Edit Profile
                      </Button>
                    )}
                  </div>

                  {!isEditingProfile && isCompanyComplete ? (
                    <div className="rounded-xl border border-slate-200 border-t-4 border-t-cyan-600 bg-white p-6 space-y-5">
                      <div>
                        <h2 className="text-xl font-bold text-slate-900">{savedProfile.companyName}</h2>
                        <p className="text-sm font-medium text-cyan-700 mt-0.5">{savedProfile.designation}</p>
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 pt-3 border-t border-slate-100 text-sm">
                        <div className="flex items-center gap-2 text-slate-700">
                          <MapPin className="h-4 w-4 text-slate-400 shrink-0" />
                          <span>{savedProfile.location || 'Not set'}</span>
                        </div>
                        <div className="flex items-center gap-2 text-slate-700">
                          <Users className="h-4 w-4 text-slate-400 shrink-0" />
                          <span>{savedProfile.companySize || 'Team size not set'}</span>
                        </div>
                        <div className="flex items-center gap-2 text-slate-700">
                          <Globe className="h-4 w-4 text-slate-400 shrink-0" />
                          <span>{savedProfile.companyWebsite || 'Website not set'}</span>
                        </div>
                      </div>
                      {savedProfile.hiringDomains && (
                        <div className="pt-3 border-t border-slate-100">
                          <p className="text-xs font-bold uppercase tracking-wider text-slate-400 mb-2">Hiring Domains</p>
                          <div className="flex flex-wrap gap-2">
                            {savedProfile.hiringDomains.split(',').map((d) => d.trim()).filter(Boolean).map((d) => (
                              <span key={d} className="px-2.5 py-1 rounded-lg bg-cyan-50 border border-cyan-200 text-xs font-semibold text-cyan-800">
                                {d}
                              </span>
                            ))}
                          </div>
                        </div>
                      )}
                    </div>
                  ) : (
                    <form onSubmit={handleSaveProfile} className="rounded-xl border border-slate-200 bg-white p-6 space-y-4">
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                        <div className="space-y-1.5">
                          <Label htmlFor="companyName">Company Name *</Label>
                          <Input
                            id="companyName"
                            required
                            value={profile.companyName}
                            onChange={(e) => setProfile({ ...profile, companyName: e.target.value })}
                            placeholder="e.g. Acme Engineering"
                          />
                        </div>
                        <div className="space-y-1.5">
                          <Label htmlFor="designation">Your Role / Designation *</Label>
                          <Input
                            id="designation"
                            required
                            value={profile.designation}
                            onChange={(e) => setProfile({ ...profile, designation: e.target.value })}
                            placeholder="e.g. Technical Recruiter / Talent Lead"
                          />
                        </div>
                        <div className="space-y-1.5">
                          <Label htmlFor="location">Location</Label>
                          <Input
                            id="location"
                            value={profile.location}
                            onChange={(e) => setProfile({ ...profile, location: e.target.value })}
                            placeholder="e.g. Bengaluru, India"
                          />
                        </div>
                        <div className="space-y-1.5">
                          <Label htmlFor="companySize">Company Size</Label>
                          <Input
                            id="companySize"
                            value={profile.companySize}
                            onChange={(e) => setProfile({ ...profile, companySize: e.target.value })}
                            placeholder="e.g. 50-200 employees"
                          />
                        </div>
                        <div className="space-y-1.5 sm:col-span-2">
                          <Label htmlFor="companyWebsite">Company Website</Label>
                          <Input
                            id="companyWebsite"
                            value={profile.companyWebsite}
                            onChange={(e) => setProfile({ ...profile, companyWebsite: e.target.value })}
                            placeholder="https://company.com"
                          />
                        </div>
                        <div className="space-y-1.5 sm:col-span-2">
                          <Label htmlFor="hiringDomains">Hiring Domains (comma separated)</Label>
                          <Input
                            id="hiringDomains"
                            value={profile.hiringDomains}
                            onChange={(e) => setProfile({ ...profile, hiringDomains: e.target.value })}
                            placeholder="e.g. Java Backend, Cloud & DevOps, AI/ML"
                          />
                        </div>
                      </div>

                      <div className="flex justify-end gap-2.5 pt-2">
                        {isCompanyComplete && (
                          <Button
                            type="button"
                            variant="outline"
                            onClick={() => {
                              setProfile(savedProfile);
                              setIsEditingProfile(false);
                            }}
                          >
                            <X className="h-4 w-4" /> Cancel
                          </Button>
                        )}
                        <Button type="submit" disabled={isSavingProfile}>
                          <Save className="h-4 w-4" /> {isSavingProfile ? 'Saving...' : 'Save Company Profile'}
                        </Button>
                      </div>
                    </form>
                  )}
                </>
              )}

              {tab === 'jobs' && (
                <>
                  <div>
                    <h1 className="text-2xl font-bold tracking-tight text-slate-900">Open Roles</h1>
                    <p className="text-sm text-slate-600 mt-0.5">Post and manage hiring requisitions in your isolated workspace.</p>
                  </div>

                  <form onSubmit={handlePostJob} className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
                    <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">Post New Role</h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
                      <Input
                        required
                        placeholder="Role title (e.g. Java Developer)"
                        value={jobForm.title}
                        onChange={(e) => setJobForm({ ...jobForm, title: e.target.value })}
                      />
                      <Input
                        required
                        placeholder="Domain (e.g. Backend)"
                        value={jobForm.domain}
                        onChange={(e) => setJobForm({ ...jobForm, domain: e.target.value })}
                      />
                      <Input
                        required
                        placeholder="Location (e.g. Remote / Pune)"
                        value={jobForm.location}
                        onChange={(e) => setJobForm({ ...jobForm, location: e.target.value })}
                      />
                      <Input
                        required
                        placeholder="Type (e.g. Full-Time)"
                        value={jobForm.employmentType}
                        onChange={(e) => setJobForm({ ...jobForm, employmentType: e.target.value })}
                      />
                    </div>
                    <div className="flex justify-end">
                      <Button type="submit" disabled={isPostingJob}>
                        <Plus className="h-4 w-4" /> {isPostingJob ? 'Posting...' : 'Post Role'}
                      </Button>
                    </div>
                  </form>

                  <div className="space-y-3">
                    {jobs.length === 0 ? (
                      <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
                        No open roles yet. Post your first requisition above.
                      </div>
                    ) : (
                      jobs.map((job) => (
                        <div key={job.id} className="rounded-xl border border-slate-200 bg-white p-4 flex items-center justify-between gap-4">
                          <div className="min-w-0">
                            <div className="flex items-center gap-2 flex-wrap">
                              <h3 className="text-base font-bold text-slate-900">{job.title}</h3>
                              <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200">
                                {job.status}
                              </span>
                            </div>
                            <p className="text-xs text-slate-500 mt-1">
                              {job.domain} · {job.location} · {job.employmentType}
                            </p>
                          </div>
                          <Button variant="outline" size="sm" onClick={() => handleDeleteJob(job.id)}>
                            <Trash2 className="h-4 w-4 text-red-500" />
                          </Button>
                        </div>
                      ))
                    )}
                  </div>
                </>
              )}

              {tab === 'verified' && (
                <>
                  <div>
                    <h1 className="text-2xl font-bold tracking-tight text-slate-900">Verified Certified Candidates</h1>
                    <p className="text-sm text-slate-600 mt-0.5">
                      Displays only certified students who explicitly opted in to share their verified certificate and skill report.
                    </p>
                  </div>

                  {verifiedCandidates.length === 0 ? (
                    <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-500">
                      No consented certified candidates match your hiring domains yet. Update your Company Profile hiring domains to improve matching.
                    </div>
                  ) : (
                    <div className="space-y-4">
                      {verifiedCandidates.map((c) => (
                        <div key={c.matchId} className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
                          <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-3">
                            <div className="space-y-1">
                              <div className="flex flex-wrap items-center gap-2">
                                <h3 className="text-lg font-bold text-slate-900">{c.studentName}</h3>
                                <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-teal-50 text-teal-800 border border-teal-200">
                                  {c.achievementLevel}
                                </span>
                                <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-cyan-50 text-cyan-800 border border-cyan-200">
                                  {c.matchScore}% Match
                                </span>
                                <span className="text-[11px] font-bold px-2 py-0.5 rounded bg-slate-100 text-slate-700">
                                  {c.status}
                                </span>
                              </div>
                              <p className="text-xs text-slate-500">
                                {c.studentEmail} · {c.domainName} · Cert ID: <span className="font-mono">{c.certificateCode}</span>
                              </p>
                            </div>
                            <div className="flex flex-wrap gap-2 shrink-0">
                              <Button
                                variant="outline"
                                size="sm"
                                onClick={() => window.open(c.verificationUrl || `/verify/${c.certificateCode}`, '_blank')}
                              >
                                <ExternalLink className="h-3.5 w-3.5" /> Verify Cert
                              </Button>
                              {c.status === 'MATCHED' && (
                                <Button variant="outline" size="sm" onClick={() => handleShortlist(c.matchId)}>
                                  <CheckCircle2 className="h-3.5 w-3.5" /> Shortlist
                                </Button>
                              )}
                              <Button
                                size="sm"
                                onClick={() => {
                                  setInvitingMatchId(invitingMatchId === c.matchId ? null : c.matchId);
                                  setCandidateInviteForm((prev) => ({ ...prev, roleTitle: prev.roleTitle || c.domainName }));
                                }}
                              >
                                <Send className="h-3.5 w-3.5" /> Invite to Interview
                              </Button>
                            </div>
                          </div>

                          {c.summary && (
                            <p className="text-xs text-slate-700 bg-slate-50 border border-slate-100 rounded-lg p-3 leading-relaxed">
                              {c.summary}
                            </p>
                          )}

                          <div className="flex flex-wrap gap-3 text-xs text-slate-600">
                            {c.initialScore && <span>Baseline: <strong>{c.initialScore}</strong> ({c.initialLevel})</span>}
                            {typeof c.averageStepScorePct === 'number' && <span>Avg Milestone: <strong>{c.averageStepScorePct}%</strong></span>}
                            {Object.entries(c.finalExamScores || {}).map(([tier, sc]) => (
                              <span key={tier}>{tier}: <strong>{sc}%</strong></span>
                            ))}
                          </div>

                          {invitingMatchId === c.matchId && (
                            <form
                              onSubmit={(e) => handleSendCandidateInvite(e, c.matchId)}
                              className="rounded-lg border border-cyan-200 bg-cyan-50/50 p-4 space-y-3"
                            >
                              <p className="text-xs font-bold uppercase tracking-wider text-cyan-800">Send Interview Invitation</p>
                              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                                <Input
                                  required
                                  placeholder="Role Title"
                                  value={candidateInviteForm.roleTitle}
                                  onChange={(e) => setCandidateInviteForm({ ...candidateInviteForm, roleTitle: e.target.value })}
                                />
                                <Input
                                  required
                                  type="datetime-local"
                                  value={candidateInviteForm.scheduledAt}
                                  onChange={(e) => setCandidateInviteForm({ ...candidateInviteForm, scheduledAt: e.target.value })}
                                />
                                <Input
                                  required
                                  placeholder="Interview Mode"
                                  value={candidateInviteForm.interviewMode}
                                  onChange={(e) => setCandidateInviteForm({ ...candidateInviteForm, interviewMode: e.target.value })}
                                />
                              </div>
                              <Textarea
                                placeholder="Optional message to candidate..."
                                value={candidateInviteForm.message}
                                onChange={(e) => setCandidateInviteForm({ ...candidateInviteForm, message: e.target.value })}
                                className="min-h-[60px] bg-white"
                              />
                              <div className="flex justify-end gap-2">
                                <Button type="button" variant="outline" size="sm" onClick={() => setInvitingMatchId(null)}>
                                  Cancel
                                </Button>
                                <Button type="submit" size="sm" disabled={isSendingInvite}>
                                  {isSendingInvite ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Send className="h-3.5 w-3.5" />}
                                  Send Invite
                                </Button>
                              </div>
                            </form>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </>
              )}

              {tab === 'interviews' && (
                <>
                  <div>
                    <h1 className="text-2xl font-bold tracking-tight text-slate-900">Direct Interviews</h1>
                    <p className="text-sm text-slate-600 mt-0.5">Track scheduled interviews independently inside your recruiter database.</p>
                  </div>

                  <form onSubmit={handleScheduleInterview} className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
                    <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">Schedule Interview</h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                      <Input
                        required
                        placeholder="Candidate Name"
                        value={interviewForm.candidateName}
                        onChange={(e) => setInterviewForm({ ...interviewForm, candidateName: e.target.value })}
                      />
                      <Input
                        required
                        type="email"
                        placeholder="Candidate Email"
                        value={interviewForm.candidateEmail}
                        onChange={(e) => setInterviewForm({ ...interviewForm, candidateEmail: e.target.value })}
                      />
                      <Input
                        required
                        placeholder="Target Role"
                        value={interviewForm.targetRole}
                        onChange={(e) => setInterviewForm({ ...interviewForm, targetRole: e.target.value })}
                      />
                      <Input
                        required
                        type="datetime-local"
                        value={interviewForm.scheduledAt}
                        onChange={(e) => setInterviewForm({ ...interviewForm, scheduledAt: e.target.value })}
                      />
                      <Input
                        required
                        placeholder="Mode (e.g. Video / On-Site)"
                        value={interviewForm.interviewMode}
                        onChange={(e) => setInterviewForm({ ...interviewForm, interviewMode: e.target.value })}
                      />
                    </div>
                    <Textarea
                      placeholder="Optional interview notes..."
                      value={interviewForm.notes}
                      onChange={(e) => setInterviewForm({ ...interviewForm, notes: e.target.value })}
                      className="min-h-[70px]"
                    />
                    <div className="flex justify-end">
                      <Button type="submit" disabled={isScheduling}>
                        <CalendarClock className="h-4 w-4" /> {isScheduling ? 'Scheduling...' : 'Schedule Interview'}
                      </Button>
                    </div>
                  </form>

                  <div className="space-y-3">
                    {interviews.length === 0 ? (
                      <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
                        No interviews scheduled yet.
                      </div>
                    ) : (
                      interviews.map((item) => (
                        <div key={item.id} className="rounded-xl border border-slate-200 bg-white p-4 flex items-start justify-between gap-4">
                          <div className="min-w-0">
                            <div className="flex items-center gap-2 flex-wrap">
                              <h3 className="text-base font-bold text-slate-900">{item.candidateName}</h3>
                              <span className="text-xs text-slate-500">({item.candidateEmail})</span>
                              <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-cyan-50 text-cyan-800 border border-cyan-200">
                                {item.status}
                              </span>
                            </div>
                            <p className="text-xs text-slate-600 mt-1">
                              {item.targetRole} · {item.scheduledAt.replace('T', ' ')} · {item.interviewMode}
                            </p>
                            {item.notes && <p className="text-xs text-slate-500 mt-1">{item.notes}</p>}
                          </div>
                          <Button variant="outline" size="sm" onClick={() => handleDeleteInterview(item.id)}>
                            <Trash2 className="h-4 w-4 text-red-500" />
                          </Button>
                        </div>
                      ))
                    )}
                  </div>
                </>
              )}
            </div>
          )}
        </main>
      </div>
    </div>
  );
};

export default RecruiterPortal;
