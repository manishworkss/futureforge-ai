import React, { useEffect, useState, useRef } from 'react'
import axios from 'axios'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/textarea'
import { Progress } from '@/components/ui/progress'
import { Skeleton } from '@/components/ui/skeleton'
import { toast } from 'sonner'
import api, { getApiErrorMessage } from '@/lib/api'
import { getProfileCalibration, PROFILE_UPDATED_EVENT } from '@/lib/profileCalibration'
import { Link } from 'react-router-dom'
import { motion } from 'framer-motion'
import {
  User,
  Save,
  GitBranch,
  Link as LinkIcon,
  Code,
  Globe,
  Upload,
  CheckCircle2,
  Circle,
  FileText,
  Pencil,
  ArrowRight,
  GraduationCap,
  Target,
  Mail,
  ExternalLink,
  X,
} from 'lucide-react'

function getInitials(name?: string): string {
  if (!name || !name.trim()) return 'FF';
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function safeExternalUrl(url?: string): string | null {
  if (!url || !url.trim()) return null;
  try {
    const parsed = new URL(url.trim());
    return parsed.protocol === 'http:' || parsed.protocol === 'https:' ? parsed.toString() : null;
  } catch {
    return null;
  }
}

interface ProfileData {
  id?: number;
  education: string;
  bio: string;
  semester: number;
  careerGoal: string;
  interests: string[];
  skills: string[];
  linkedinUrl?: string;
  githubUrl?: string;
  leetcodeUrl?: string;
  portfolioUrl?: string;
}

export const Profile = () => {
  const [profile, setProfile] = useState<ProfileData>({
    education: '',
    bio: '',
    semester: 0,
    careerGoal: '',
    interests: [],
    skills: [],
    linkedinUrl: '',
    githubUrl: '',
    leetcodeUrl: '',
    portfolioUrl: ''
  });
  
  const [savedProfile, setSavedProfile] = useState<ProfileData | null>(null);
  const [userInfo, setUserInfo] = useState<{ fullName: string; email: string }>({ fullName: '', email: '' });
  const [isEditing, setIsEditing] = useState(true);
  const [skillsInput, setSkillsInput] = useState('');
  const [interestsInput, setInterestsInput] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [isUploading, setIsUploading] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    let cancelled = false;

    api.get('/api/auth/me')
      .then((res) => {
        if (cancelled) return;
        const me = res.data?.data ?? res.data;
        setUserInfo({
          fullName: me?.fullName || '',
          email: me?.email || '',
        });
      })
      .catch(() => {
        // Optional display metadata
      });

    api.get('/api/profile')
      .then((response) => {
        if (cancelled) return;
        const data = response.data?.data ?? response.data;
        const loaded: ProfileData = {
          id: data.id,
          education: data.education || '',
          bio: data.bio || '',
          semester: data.semester || 0,
          careerGoal: data.careerGoal || '',
          interests: data.interests || [],
          skills: data.skills || [],
          linkedinUrl: data.linkedinUrl || '',
          githubUrl: data.githubUrl || '',
          leetcodeUrl: data.leetcodeUrl || '',
          portfolioUrl: data.portfolioUrl || ''
        };
        setProfile(loaded);
        setSavedProfile(loaded);
        setSkillsInput(loaded.skills.join(', '));
        setInterestsInput(loaded.interests.join(', '));
        setIsEditing(!getProfileCalibration(loaded).isCalibrated);
      })
      .catch((error) => {
        if (!cancelled && (!axios.isAxiosError(error) || error.response?.status !== 404)) {
          toast.error(getApiErrorMessage(error, 'Failed to load profile'));
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, []);

  const handleFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    setIsUploading(true);
    const formData = new FormData();
    formData.append('file', file);

    try {
      toast.info('Extracting neural data from resume...');
      const response = await api.post('/api/profile/upload-resume', formData, {
        headers: {
          'Content-Type': 'multipart/form-data'
        }
      });

      const rawData = response.data.data;
      const parsedData = typeof rawData === 'string' ? JSON.parse(rawData) : rawData;

      setProfile(prev => ({
        ...prev,
        bio: parsedData.bio || prev.bio,
        education: parsedData.education || prev.education,
        semester: parsedData.semester !== undefined ? parsedData.semester : prev.semester,
        careerGoal: parsedData.careerGoal || prev.careerGoal,
        linkedinUrl: parsedData.linkedinUrl || prev.linkedinUrl,
        githubUrl: parsedData.githubUrl || prev.githubUrl,
        leetcodeUrl: parsedData.leetcodeUrl || prev.leetcodeUrl,
        portfolioUrl: parsedData.portfolioUrl || prev.portfolioUrl,
        skills: parsedData.skills || prev.skills,
        interests: parsedData.interests || prev.interests,
      }));

      if (parsedData.skills && parsedData.skills.length > 0) {
        setSkillsInput(parsedData.skills.join(', '));
      }
      if (parsedData.interests && parsedData.interests.length > 0) {
        setInterestsInput(parsedData.interests.join(', '));
      }

      toast.success('Resume parsed successfully! Please review and sync your data.');
    } catch (error) {
      toast.error('Failed to parse resume: ' + getApiErrorMessage(error, 'Invalid PDF'));
    } finally {
      setIsUploading(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const isValidOptionalHttpUrl = (value?: string) => {
    if (!value || !value.trim()) return true;
    return /^https?:\/\/.+$/i.test(value.trim());
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (profile.semester < 1 || profile.semester > 16) {
      toast.error('Semester must be between 1 and 16.');
      return;
    }
    const urlChecks = [
      { label: 'LinkedIn URL', value: profile.linkedinUrl },
      { label: 'GitHub URL', value: profile.githubUrl },
      { label: 'LeetCode URL', value: profile.leetcodeUrl },
      { label: 'Portfolio URL', value: profile.portfolioUrl },
    ];
    for (const item of urlChecks) {
      if (!isValidOptionalHttpUrl(item.value)) {
        toast.error(`${item.label} must start with http:// or https://`);
        return;
      }
    }

    setIsSaving(true);
    try {
      const payload = {
        ...profile,
        skills: skillsInput.split(',').map(s => s.trim()).filter(s => s !== ''),
        interests: interestsInput.split(',').map(s => s.trim()).filter(s => s !== '')
      };

      await api.put('/api/profile', payload);

      const calibration = getProfileCalibration(payload);
      window.dispatchEvent(new Event(PROFILE_UPDATED_EVENT));
      toast.success(
        calibration.isCalibrated
          ? 'Profile calibrated! All platform stages are now unlocked.'
          : 'Profile saved. Add your education, skills, interests, and career goal to unlock all stages.'
      );

      setProfile(prev => ({
        ...prev,
        skills: payload.skills,
        interests: payload.interests
      }));
      setSavedProfile({
        ...profile,
        skills: payload.skills,
        interests: payload.interests,
      });
      if (calibration.isCalibrated) {
        setIsEditing(false);
      }
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to save profile'));
    } finally {
      setIsSaving(false);
    }
  };

  // Live calibration status from current form inputs
  const liveSkills = skillsInput.split(',').map(s => s.trim()).filter(Boolean);
  const liveInterests = interestsInput.split(',').map(s => s.trim()).filter(Boolean);
  const liveCalibration = getProfileCalibration({
    education: profile.education,
    careerGoal: profile.careerGoal,
    skills: liveSkills,
    interests: liveInterests,
  });

  const requiredCount = 4 - liveCalibration.missing.length;
  const completionScore = Math.round((requiredCount / 4) * 100);
  const savedCalibration = getProfileCalibration(savedProfile);

  const handleCancelEdit = () => {
    if (savedProfile) {
      setProfile(savedProfile);
      setSkillsInput(savedProfile.skills.join(', '));
      setInterestsInput(savedProfile.interests.join(', '));
    }
    setIsEditing(false);
  };

  if (isLoading) {
    return (
      <div className="space-y-6 p-4 sm:p-6 lg:p-8 max-w-6xl mx-auto">
        <Skeleton className="h-9 w-1/3" />
        <Skeleton className="h-5 w-1/2" />
        <Skeleton className="h-[420px] w-full rounded-xl" />
      </div>
    );
  }

  // Read-only Profile View once calibrated
  if (!isEditing && savedCalibration.isCalibrated && savedProfile) {
    const socialLinks = [
      { label: 'LinkedIn', url: safeExternalUrl(savedProfile.linkedinUrl), icon: LinkIcon, color: 'text-[#0A66C2]' },
      { label: 'GitHub', url: safeExternalUrl(savedProfile.githubUrl), icon: GitBranch, color: 'text-slate-800' },
      { label: 'LeetCode', url: safeExternalUrl(savedProfile.leetcodeUrl), icon: Code, color: 'text-orange-500' },
      { label: 'Portfolio', url: safeExternalUrl(savedProfile.portfolioUrl), icon: Globe, color: 'text-teal-600' },
    ].filter((item): item is { label: string; url: string; icon: typeof LinkIcon; color: string } => Boolean(item.url));

    return (
      <motion.div
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.25 }}
        className="space-y-6 p-4 sm:p-6 lg:p-8 max-w-5xl mx-auto pb-16"
      >
        {/* Profile Header Card */}
        <section className="rounded-2xl border border-slate-200 border-t-4 border-t-cyan-600 bg-white overflow-hidden">
          <div className="h-12 border-b border-slate-200 bg-slate-50 bg-[linear-gradient(to_right,#e2e8f055_1px,transparent_1px),linear-gradient(to_bottom,#e2e8f055_1px,transparent_1px)] bg-[size:20px_20px] px-6 flex items-center justify-end gap-2">
            <span className="text-[11px] font-semibold text-slate-600 bg-white border border-slate-200 rounded-md px-2.5 py-0.5 tabular-nums">
              {savedProfile.skills.length} Skills
            </span>
            <span className="text-[11px] font-semibold text-slate-600 bg-white border border-slate-200 rounded-md px-2.5 py-0.5 tabular-nums">
              {savedProfile.interests.length} Interests
            </span>
            {savedProfile.semester > 0 && (
              <span className="text-[11px] font-semibold text-cyan-700 bg-cyan-50 border border-cyan-200 rounded-md px-2.5 py-0.5 tabular-nums">
                Sem {savedProfile.semester}
              </span>
            )}
          </div>
          <div className="px-6 pb-6 pt-0">
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-5">
              <div className="flex items-start sm:items-center gap-4">
                <div className="-mt-6 h-20 w-20 rounded-2xl bg-cyan-600 text-white border-4 border-white shadow-sm flex items-center justify-center text-2xl font-bold shrink-0 relative z-10">
                  {getInitials(userInfo.fullName)}
                </div>
                <div className="pt-3 sm:pt-3 min-w-0">
                  <div className="flex items-center gap-2 flex-wrap">
                    <h1 className="text-2xl font-bold tracking-tight text-slate-900">
                      {userInfo.fullName || 'Student Profile'}
                    </h1>
                    <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 border border-emerald-200 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
                      <CheckCircle2 className="h-3.5 w-3.5" /> Calibrated
                    </span>
                  </div>
                  {userInfo.email && (
                    <p className="text-sm text-slate-500 flex items-center gap-1.5 mt-0.5">
                      <Mail className="h-3.5 w-3.5" /> {userInfo.email}
                    </p>
                  )}
                </div>
              </div>

              <div className="flex flex-wrap gap-2.5 sm:pt-3">
                <Button variant="outline" onClick={() => setIsEditing(true)}>
                  <Pencil className="h-4 w-4" /> Edit Profile
                </Button>
                <Link to="/domains">
                  <Button>
                    Domain Matching <ArrowRight className="h-4 w-4" />
                  </Button>
                </Link>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-4 border-t border-slate-100">
              <div className="flex items-start gap-3 rounded-xl bg-slate-50 border border-slate-100 p-3.5">
                <GraduationCap className="h-5 w-5 text-cyan-600 shrink-0 mt-0.5" />
                <div className="min-w-0">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Education</p>
                  <p className="text-sm font-semibold text-slate-900 mt-0.5 break-words">
                    {savedProfile.education}
                    {savedProfile.semester > 0 ? ` · Semester ${savedProfile.semester}` : ''}
                  </p>
                </div>
              </div>
              <div className="flex items-start gap-3 rounded-xl bg-slate-50 border border-slate-100 p-3.5">
                <Target className="h-5 w-5 text-cyan-600 shrink-0 mt-0.5" />
                <div className="min-w-0">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Career Goal</p>
                  <p className="text-sm font-semibold text-slate-900 mt-0.5 break-words">
                    {savedProfile.careerGoal}
                  </p>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Details Grid */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
          {savedProfile.bio && (
            <section className="rounded-xl border border-slate-200 bg-white p-5 md:col-span-2">
              <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 mb-2">About</h2>
              <p className="text-sm leading-relaxed text-slate-700">{savedProfile.bio}</p>
            </section>
          )}

          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 mb-3">
              Skills ({savedProfile.skills.length})
            </h2>
            <div className="flex flex-wrap gap-2">
              {savedProfile.skills.map((skill, idx) => (
                <span
                  key={`${skill}-${idx}`}
                  className="px-2.5 py-1 rounded-lg bg-slate-100 border border-slate-200 text-xs font-semibold text-slate-800"
                >
                  {skill}
                </span>
              ))}
            </div>
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500 mb-3">
              Interests ({savedProfile.interests.length})
            </h2>
            <div className="flex flex-wrap gap-2">
              {savedProfile.interests.map((interest, idx) => (
                <span
                  key={`${interest}-${idx}`}
                  className="px-2.5 py-1 rounded-lg bg-cyan-50 border border-cyan-200 text-xs font-semibold text-cyan-800"
                >
                  {interest}
                </span>
              ))}
            </div>
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5 md:col-span-2">
            <div className="flex items-center justify-between mb-3">
              <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">
                Social &amp; Coding Profiles
              </h2>
              <button
                type="button"
                onClick={() => setIsEditing(true)}
                className="text-xs font-semibold text-cyan-700 hover:underline"
              >
                {socialLinks.length > 0 ? 'Update links' : 'Add links'}
              </button>
            </div>
            {socialLinks.length > 0 ? (
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
                {socialLinks.map((item) => {
                  const Icon = item.icon;
                  return (
                    <a
                      key={item.label}
                      href={item.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="flex items-center justify-between gap-2 rounded-lg border border-slate-200 bg-slate-50/70 hover:bg-white hover:border-cyan-300 px-3.5 py-2.5 text-sm font-semibold text-slate-800 transition-colors"
                    >
                      <span className="flex items-center gap-2 min-w-0">
                        <Icon className={`h-4 w-4 shrink-0 ${item.color}`} />
                        <span className="truncate">{item.label}</span>
                      </span>
                      <ExternalLink className="h-3.5 w-3.5 text-slate-400 shrink-0" />
                    </a>
                  );
                })}
              </div>
            ) : (
              <p className="text-sm text-slate-500">No links added yet.</p>
            )}
          </section>
        </div>
      </motion.div>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="space-y-6 p-4 sm:p-6 lg:p-8 max-w-6xl mx-auto pb-16"
    >
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <span className="text-xs font-bold uppercase tracking-wider text-cyan-700">
            Step 01 · Onboarding
          </span>
          <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-900 mt-1 flex items-center gap-2.5">
            <User className="h-7 w-7 text-cyan-600 shrink-0" />
            Student Profile
          </h1>
          <p className="text-slate-600 text-sm sm:text-base mt-1">
            Complete the 4 required details below to unlock Domain Matching, Career Analysis, Diagnostic Test, and Roadmap.
          </p>
        </div>
        <div className="shrink-0">
          <input
            type="file"
            accept=".pdf"
            ref={fileInputRef}
            onChange={handleFileUpload}
            className="hidden"
          />
          <Button
            type="button"
            variant="outline"
            onClick={() => fileInputRef.current?.click()}
            disabled={isUploading}
          >
            <Upload className="w-4 h-4" />
            {isUploading ? 'Reading PDF...' : 'Upload Resume (PDF)'}
          </Button>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-3 items-start">
        {/* Main Form */}
        <form onSubmit={handleSave} className="lg:col-span-2 space-y-5">

          {/* Box 1: Quick Resume Tip Banner */}
          <div className="rounded-xl border border-cyan-200 bg-cyan-50/70 px-4 py-3 flex items-center justify-between gap-3">
            <div className="flex items-center gap-3 min-w-0">
              <FileText className="h-4 w-4 text-cyan-700 shrink-0" />
              <p className="text-xs sm:text-sm text-cyan-900">
                Have a resume ready? Upload a <strong>.pdf</strong> above to auto-fill these boxes, then review and save.
              </p>
            </div>
          </div>

          {/* Box 2: Required Details */}
          <section className="rounded-xl border border-slate-200 bg-white overflow-hidden">
            <div className="px-5 py-4 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between gap-2">
              <div>
                <h2 className="text-base font-bold text-slate-900">Required Details</h2>
                <p className="text-xs text-slate-500 mt-0.5">Needed to unlock all locked modules and calibrate AI Mentor.</p>
              </div>
              <span className="text-xs font-semibold px-2.5 py-1 rounded-full bg-cyan-50 text-cyan-800 border border-cyan-200 shrink-0">
                {requiredCount} / 4 Filled
              </span>
            </div>

            <div className="p-5 grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div className="space-y-1.5 sm:col-span-2">
                <Label htmlFor="education" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  Education <span className="text-red-500">*</span>
                </Label>
                <Input
                  id="education"
                  placeholder="e.g. BCA (Computer Applications), Parul University"
                  value={profile.education}
                  onChange={(e) => setProfile({ ...profile, education: e.target.value })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>

              <div className="space-y-1.5 sm:col-span-2">
                <Label htmlFor="careerGoal" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  Career Goal <span className="text-red-500">*</span>
                </Label>
                <Input
                  id="careerGoal"
                  placeholder="e.g. Java Backend Developer / Cloud Engineer"
                  value={profile.careerGoal}
                  onChange={(e) => setProfile({ ...profile, careerGoal: e.target.value })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>

              <div className="space-y-1.5 sm:col-span-2">
                <Label htmlFor="skills" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  Skills <span className="text-red-500">*</span>
                  <span className="text-xs font-normal text-slate-400">(comma separated)</span>
                </Label>
                <Textarea
                  id="skills"
                  placeholder="e.g. Java, SQL, Spring Boot, React, Git"
                  value={skillsInput}
                  onChange={(e) => setSkillsInput(e.target.value)}
                  className="min-h-[84px] bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500 resize-y"
                />
                {liveSkills.length > 0 && (
                  <div className="flex flex-wrap gap-1.5 pt-1">
                    {liveSkills.slice(0, 12).map((skill, idx) => (
                      <span
                        key={`${skill}-${idx}`}
                        className="px-2 py-0.5 text-xs font-medium rounded-md bg-slate-100 text-slate-700 border border-slate-200"
                      >
                        {skill}
                      </span>
                    ))}
                  </div>
                )}
              </div>

              <div className="space-y-1.5 sm:col-span-2">
                <Label htmlFor="interests" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  Interests <span className="text-red-500">*</span>
                  <span className="text-xs font-normal text-slate-400">(comma separated)</span>
                </Label>
                <Textarea
                  id="interests"
                  placeholder="e.g. Backend Engineering, AI/ML, Cloud & DevOps"
                  value={interestsInput}
                  onChange={(e) => setInterestsInput(e.target.value)}
                  className="min-h-[84px] bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500 resize-y"
                />
                {liveInterests.length > 0 && (
                  <div className="flex flex-wrap gap-1.5 pt-1">
                    {liveInterests.slice(0, 10).map((interest, idx) => (
                      <span
                        key={`${interest}-${idx}`}
                        className="px-2 py-0.5 text-xs font-medium rounded-md bg-cyan-50 text-cyan-800 border border-cyan-200"
                      >
                        {interest}
                      </span>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </section>

          {/* Box 3: About You (Optional) */}
          <section className="rounded-xl border border-slate-200 bg-white overflow-hidden">
            <div className="px-5 py-4 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between">
              <div>
                <h2 className="text-base font-bold text-slate-900">Academic Info &amp; Bio</h2>
                <p className="text-xs text-slate-500 mt-0.5">Optional extra context for personalized roadmaps.</p>
              </div>
              <span className="text-xs font-medium text-slate-400">Optional</span>
            </div>

            <div className="p-5 grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div className="space-y-1.5 sm:col-span-2">
                <Label htmlFor="bio" className="text-sm font-semibold text-slate-800">
                  Short Bio
                </Label>
                <Input
                  id="bio"
                  placeholder="e.g. Final-year BCA student aiming for backend roles"
                  value={profile.bio}
                  onChange={(e) => setProfile({ ...profile, bio: e.target.value })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="semester" className="text-sm font-semibold text-slate-800">
                  Current Semester
                </Label>
                <Input
                  id="semester"
                  type="number"
                  min="1"
                  max="12"
                  placeholder="e.g. 5"
                  value={profile.semester || ''}
                  onChange={(e) => setProfile({ ...profile, semester: parseInt(e.target.value) || 0 })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>
            </div>
          </section>

          {/* Box 4: Social & Coding Profiles (Optional) */}
          <section className="rounded-xl border border-slate-200 bg-white overflow-hidden">
            <div className="px-5 py-4 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between">
              <div>
                <h2 className="text-base font-bold text-slate-900">Social &amp; Coding Links</h2>
                <p className="text-xs text-slate-500 mt-0.5">Optional links for recruiter &amp; portfolio context.</p>
              </div>
              <span className="text-xs font-medium text-slate-400">Optional</span>
            </div>

            <div className="p-5 grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div className="space-y-1.5">
                <Label htmlFor="linkedinUrl" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  <LinkIcon className="w-3.5 h-3.5 text-[#0A66C2]" /> LinkedIn
                </Label>
                <Input
                  id="linkedinUrl"
                  placeholder="https://linkedin.com/in/username"
                  value={profile.linkedinUrl}
                  onChange={(e) => setProfile({ ...profile, linkedinUrl: e.target.value })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="githubUrl" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  <GitBranch className="w-3.5 h-3.5 text-slate-800" /> GitHub
                </Label>
                <Input
                  id="githubUrl"
                  placeholder="https://github.com/username"
                  value={profile.githubUrl}
                  onChange={(e) => setProfile({ ...profile, githubUrl: e.target.value })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="leetcodeUrl" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  <Code className="w-3.5 h-3.5 text-orange-500" /> LeetCode
                </Label>
                <Input
                  id="leetcodeUrl"
                  placeholder="https://leetcode.com/u/username"
                  value={profile.leetcodeUrl}
                  onChange={(e) => setProfile({ ...profile, leetcodeUrl: e.target.value })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="portfolioUrl" className="text-sm font-semibold text-slate-800 flex items-center gap-1.5">
                  <Globe className="w-3.5 h-3.5 text-teal-600" /> Portfolio Website
                </Label>
                <Input
                  id="portfolioUrl"
                  placeholder="https://yourwebsite.com"
                  value={profile.portfolioUrl}
                  onChange={(e) => setProfile({ ...profile, portfolioUrl: e.target.value })}
                  className="h-10 bg-white border-slate-300 rounded-lg focus-visible:ring-cyan-500"
                />
              </div>
            </div>
          </section>

          {/* Save Footer Bar */}
          <div className="rounded-xl border border-slate-200 bg-white px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <p className="text-xs sm:text-sm text-slate-600">
              {liveCalibration.isCalibrated
                ? 'All 4 required details filled — click Save to view your profile and unlock all modules.'
                : `Missing required: ${liveCalibration.missing.join(', ')}`}
            </p>
            <div className="flex items-center gap-2.5 shrink-0">
              {savedCalibration.isCalibrated && (
                <Button type="button" variant="outline" onClick={handleCancelEdit} disabled={isSaving}>
                  <X className="w-4 h-4" /> Cancel
                </Button>
              )}
              <Button type="submit" disabled={isSaving}>
                <Save className="w-4 h-4" />
                {isSaving ? 'Saving...' : 'Save Profile'}
              </Button>
            </div>
          </div>
        </form>

        {/* Right Sidebar: Simple Unlock Checklist */}
        <aside className="space-y-5 lg:sticky lg:top-6">
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-5">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold text-slate-900">Unlock Checklist</h3>
              <span className="text-xl font-extrabold text-cyan-700 tabular-nums">{completionScore}%</span>
            </div>

            <Progress value={completionScore} className="h-2 bg-slate-100 [&>div]:bg-cyan-600" />

            <ul className="space-y-2.5">
              {[
                { label: 'Education', done: liveCalibration.hasEducation },
                { label: 'Career Goal', done: liveCalibration.hasCareerGoal },
                { label: 'Skills', done: liveCalibration.hasSkills },
                { label: 'Interests', done: liveCalibration.hasInterests },
              ].map((item) => (
                <li
                  key={item.label}
                  className={`flex items-center justify-between rounded-lg border px-3 py-2 text-sm font-medium ${
                    item.done
                      ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
                      : 'border-slate-200 bg-slate-50/70 text-slate-600'
                  }`}
                >
                  <span className="flex items-center gap-2">
                    {item.done ? (
                      <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />
                    ) : (
                      <Circle className="h-4 w-4 text-slate-300 shrink-0" />
                    )}
                    {item.label}
                  </span>
                  <span className="text-xs font-semibold">
                    {item.done ? 'Done' : 'Required'}
                  </span>
                </li>
              ))}
            </ul>

            <p className="text-xs text-slate-500 leading-relaxed pt-1 border-t border-slate-100">
              {liveCalibration.isCalibrated
                ? 'Save your profile to unlock Domain Matching, Career Analysis, Diagnostic Test, Roadmap, and Dashboard.'
                : 'Fill all 4 required boxes and click Save Profile to unlock the rest of your workspace.'}
            </p>
          </div>
        </aside>
      </div>
    </motion.div>
  )
}

export default Profile
