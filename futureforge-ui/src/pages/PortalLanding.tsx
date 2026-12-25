import { Link } from 'react-router-dom'
import { motion } from 'framer-motion'
import {
  GraduationCap,
  Briefcase,
  ArrowRight,
  LogIn,
  UserPlus,
  CheckCircle2,
  ShieldCheck,
  Target,
  BrainCircuit,
  MessageSquare,
  FileCheck2,
  CalendarCheck,
  Users,
} from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Navbar } from '@/components/layout/Navbar'
import { Footer } from '@/components/layout/Footer'

interface PortalLandingProps {
  portal: 'student' | 'recruiter';
}

export const PortalLanding = ({ portal }: PortalLandingProps) => {
  const isStudent = portal === 'student';

  const studentSteps = [
    { icon: FileCheck2, title: '01 · Calibrate Profile', desc: 'Upload a PDF resume or fill your education, skills, interests, and career goal.' },
    { icon: Target, title: '02 · Domain Matching & Analysis', desc: 'Discover best-fit tech tracks and identify exact skill gaps.' },
    { icon: BrainCircuit, title: '03 · Diagnostic Test', desc: 'Complete 10 MCQs and 2 coding tasks tailored to your domain.' },
    { icon: MessageSquare, title: '04 · Roadmap & AI Mentor', desc: 'Follow personalized milestones with 24/7 RAG-grounded FutureForge AI Mentor guidance.' },
  ];

  const recruiterPoints = [
    { icon: ShieldCheck, title: 'Pre-Verified Proof', desc: 'Review candidates backed by baseline diagnostics and roadmap milestones — not just resumes.' },
    { icon: Users, title: 'Structured Skill Reports', desc: 'Inspect education, verified tech stack, coding proofs, and career goals in one view.' },
    { icon: CalendarCheck, title: 'Direct Interview Pipeline', desc: 'Bypass 90% resume noise and move verified candidates straight into technical interviews.' },
  ];

  return (
    <div className="min-h-screen flex flex-col bg-white text-slate-900 font-sans">
      <Navbar />

      <main className="flex-1 bg-slate-50/50">
        <motion.section
          key={portal}
          initial={{ opacity: 0, y: 14 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.28, ease: 'easeOut' }}
          className="max-w-5xl mx-auto px-4 sm:px-8 py-14 sm:py-20 space-y-10"
        >
          {/* Hero */}
          <div className="rounded-2xl border border-slate-200 border-t-4 border-t-cyan-600 bg-white p-8 sm:p-10 shadow-xs space-y-6">
            <span
              className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-bold uppercase tracking-wider ${
                isStudent
                  ? 'border-cyan-200 bg-cyan-50 text-cyan-800'
                  : 'border-slate-300 bg-slate-100 text-slate-700'
              }`}
            >
              {isStudent ? <GraduationCap className="h-4 w-4" /> : <Briefcase className="h-4 w-4" />}
              {isStudent ? 'Student Workspace' : 'Recruiter Portal'}
            </span>

            <div className="space-y-3 max-w-2xl">
              <h1 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-slate-900">
                {isStudent
                  ? 'Build verified skills and unlock direct interviews.'
                  : 'Hire skill-verified talent without resume guesswork.'}
              </h1>
              <p className="text-base text-slate-600 leading-relaxed">
                {isStudent
                  ? 'Sign in to continue your calibrated roadmap, run AI gap analysis, take diagnostic assessments, or chat with your AI Mentor.'
                  : 'Sign in or create a recruiter account to explore how FutureForge replaces unscreened resume piles with verified skill reports and direct interviews.'}
              </p>
            </div>

            <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-3 pt-1">
              <Link to={`/auth/login?portal=${portal}`} className="w-full sm:w-auto">
                <Button size="lg" className="w-full sm:w-auto">
                  <LogIn className="h-4 w-4" />
                  {isStudent ? 'Student Sign In' : 'Recruiter Sign In'}
                </Button>
              </Link>
              <Link to={`/auth/register?portal=${portal}`} className="w-full sm:w-auto">
                <Button variant="outline" size="lg" className="w-full sm:w-auto">
                  <UserPlus className="h-4 w-4" />
                  {isStudent ? 'Create Student Account' : 'Create Recruiter Account'}
                </Button>
              </Link>
            </div>

            <div className="pt-4 border-t border-slate-100 flex flex-wrap items-center justify-between gap-3 text-sm">
              <span className="text-slate-500 flex items-center gap-1.5">
                <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />
                {isStudent ? 'Google OAuth2 & Email OTP supported' : 'Separate database tables, RBAC & isolated session'}
              </span>
              <Link
                to={isStudent ? '/recruiter-portal' : '/student-workspace'}
                className="font-semibold text-cyan-700 hover:underline inline-flex items-center gap-1"
              >
                {isStudent ? 'Go to Recruiter Portal' : 'Go to Student Workspace'}
                <ArrowRight className="h-3.5 w-3.5" />
              </Link>
            </div>
          </div>

          {/* Highlights Grid */}
          <div className={`grid grid-cols-1 ${isStudent ? 'sm:grid-cols-2' : 'md:grid-cols-3'} gap-5`}>
            {(isStudent ? studentSteps : recruiterPoints).map((item) => {
              const Icon = item.icon;
              return (
                <div
                  key={item.title}
                  className="rounded-xl border border-slate-200 bg-white p-5 space-y-2.5"
                >
                  <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-cyan-50 border border-cyan-100 text-cyan-700">
                    <Icon className="h-5 w-5" />
                  </div>
                  <h2 className="text-base font-bold text-slate-900">{item.title}</h2>
                  <p className="text-sm text-slate-600 leading-relaxed">{item.desc}</p>
                </div>
              );
            })}
          </div>
        </motion.section>
      </main>

      <Footer />
    </div>
  );
};

export default PortalLanding;
