import { Link, useLocation } from 'react-router-dom'
import {
  Award,
  BookOpen,
  BrainCircuit,
  Briefcase,
  CheckCircle2,
  ClipboardCheck,
  Compass,
  FileBarChart2,
  LayoutDashboard,
  Lock,
  LogOut,
  MessageSquare,
  Target,
  User,
} from 'lucide-react'
import { cn } from '@/lib/utils'
import api, { clearAuthTokens } from '@/lib/api'
import type { JourneyState, JourneyStatus } from '@/lib/journeyApi'

interface SidebarProps {
  className?: string;
  onNavigate?: () => void;
  isProfileCalibrated?: boolean;
  journeyStatus?: JourneyStatus | null;
}

export const Sidebar = ({
  className,
  onNavigate,
  isProfileCalibrated = true,
  journeyStatus,
}: SidebarProps) => {
  const location = useLocation()

  const s = journeyStatus?.states
  const links: Array<{
    name: string;
    href: string;
    icon: typeof User;
    alwaysUnlocked: boolean;
    state?: JourneyState;
  }> = [
    { name: '01 · Profile', href: '/profile', icon: User, alwaysUnlocked: true, state: s?.profile },
    { name: '02 · Initial Assessment', href: '/journey/initial-assessment', icon: BrainCircuit, alwaysUnlocked: false, state: s?.initialAssessment },
    { name: '03 · Domain Selection', href: '/journey/domains', icon: Compass, alwaysUnlocked: false, state: s?.domainSelection },
    { name: '04 · Personalized Roadmap', href: '/journey/roadmap', icon: Target, alwaysUnlocked: false, state: s?.roadmap },
    { name: '05 · Learning Workspace', href: '/journey/learn', icon: BookOpen, alwaysUnlocked: false, state: s?.learningWorkspace },
    { name: '06 · Assessments', href: '/journey/assessments', icon: ClipboardCheck, alwaysUnlocked: false, state: s?.assessments },
    { name: '07 · Final Certification', href: '/journey/final-certification', icon: Award, alwaysUnlocked: false, state: s?.finalCertification },
    { name: '08 · Skill Report', href: '/journey/skill-report', icon: FileBarChart2, alwaysUnlocked: false, state: s?.skillReport },
    { name: '09 · Career Opportunities', href: '/journey/opportunities', icon: Briefcase, alwaysUnlocked: false, state: s?.careerOpportunities },
  ]

  const extraLinks = [
    { name: 'FutureForge AI Mentor', href: '/chat', icon: MessageSquare, alwaysUnlocked: true },
    { name: 'Dashboard', href: '/dashboard', icon: LayoutDashboard, alwaysUnlocked: false },
  ]

  const renderStateIndicator = (state: JourneyState | undefined, lockedByProfile: boolean) => {
    if (lockedByProfile || state === 'LOCKED') {
      return <Lock className="h-3.5 w-3.5 shrink-0 text-slate-400" />
    }
    if (state === 'COMPLETED' || state === 'CERTIFIED') {
      return <CheckCircle2 className="h-3.5 w-3.5 shrink-0 text-emerald-600" />
    }
    if (state === 'REVISION_REQUIRED') {
      return <span className="h-2 w-2 rounded-full bg-rose-500 shrink-0" title="Revision Required" />
    }
    if (state === 'ASSESSMENT_PENDING') {
      return <span className="h-2 w-2 rounded-full bg-amber-500 shrink-0" title="Assessment Pending" />
    }
    if (state === 'IN_PROGRESS') {
      return <span className="h-2 w-2 rounded-full bg-cyan-500 shrink-0" title="In Progress" />
    }
    return null
  }

  return (
    <div className={cn("relative z-20 flex h-full w-64 flex-col border-r border-slate-200 bg-white shadow-sm shrink-0", className)}>

      {/* Brand Header */}
      <div className="flex h-16 items-center px-6 border-b border-slate-200 bg-white shrink-0">
        <Link to="/" className="flex items-center gap-3 group" onClick={onNavigate}>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl overflow-hidden shrink-0 shadow-xs border border-slate-100 bg-white transition-transform duration-200 group-hover:scale-105">
            <img src="/logo.png" alt="FutureForge Logo" className="w-full h-full object-cover" />
          </div>
          <span className="text-lg font-bold tracking-tight text-slate-900 truncate">
            FutureForge <span className="text-cyan-600">AI</span>
          </span>
        </Link>
      </div>

      <div className="flex-1 overflow-auto py-4 bg-white">
        {journeyStatus && isProfileCalibrated && (
          <div className="mx-3 mb-4 rounded-xl border border-slate-200 bg-slate-50 p-3">
            <div className="flex items-center justify-between text-[11px] font-bold text-slate-600 mb-1.5">
              <span>Journey Progress</span>
              <span className="text-cyan-700 tabular-nums">{journeyStatus.overallProgressPct}%</span>
            </div>
            <div className="h-1.5 w-full rounded-full bg-slate-200 overflow-hidden">
              <div
                className="h-full bg-cyan-600 rounded-full transition-all duration-500"
                style={{ width: `${journeyStatus.overallProgressPct}%` }}
              />
            </div>
          </div>
        )}

        <div className="px-4 mb-2 text-[11px] font-semibold text-slate-500 uppercase tracking-wider">
          Learning Journey
        </div>
        <nav className="grid gap-1 px-3">
          {links.map((link) => {
            const Icon = link.icon
            const isActive = location.pathname.startsWith(link.href)
            const lockedByProfile = !link.alwaysUnlocked && !isProfileCalibrated
            const isLocked = lockedByProfile || link.state === 'LOCKED'
            return (
              <Link
                key={link.name}
                to={link.href}
                onClick={onNavigate}
                title={isLocked ? 'Complete previous stage to unlock' : link.name}
                className={cn(
                  "group flex items-center justify-between gap-2 rounded-xl px-3 py-2 text-[13px] font-medium transition-all duration-200",
                  isActive
                    ? "bg-cyan-50 text-cyan-800 border border-cyan-200 shadow-xs"
                    : isLocked
                      ? "text-slate-400 border border-transparent hover:bg-slate-50 hover:text-slate-600"
                      : "text-slate-600 border border-transparent hover:bg-slate-100 hover:text-slate-900"
                )}
              >
                <span className="flex items-center gap-2.5 min-w-0">
                  <Icon className={cn(
                    "h-4 w-4 shrink-0 transition-colors duration-200",
                    isActive ? "text-cyan-700" : isLocked ? "text-slate-300" : "text-slate-400 group-hover:text-cyan-600"
                  )} />
                  <span className="truncate">{link.name}</span>
                </span>
                {renderStateIndicator(link.state, lockedByProfile)}
              </Link>
            )
          })}
        </nav>

        <div className="px-4 mt-5 mb-2 text-[11px] font-semibold text-slate-500 uppercase tracking-wider">
          Assistant & Overview
        </div>
        <nav className="grid gap-1 px-3">
          {extraLinks.map((link) => {
            const Icon = link.icon
            const isActive = location.pathname.startsWith(link.href)
            const isLocked = !link.alwaysUnlocked && !isProfileCalibrated
            return (
              <Link
                key={link.name}
                to={link.href}
                onClick={onNavigate}
                className={cn(
                  "group flex items-center justify-between gap-2 rounded-xl px-3 py-2 text-[13px] font-medium transition-all duration-200",
                  isActive
                    ? "bg-cyan-50 text-cyan-800 border border-cyan-200 shadow-xs"
                    : isLocked
                      ? "text-slate-400 border border-transparent hover:bg-slate-50"
                      : "text-slate-600 border border-transparent hover:bg-slate-100 hover:text-slate-900"
                )}
              >
                <span className="flex items-center gap-2.5 min-w-0">
                  <Icon className={cn(
                    "h-4 w-4 shrink-0",
                    isActive ? "text-cyan-700" : isLocked ? "text-slate-300" : "text-slate-400 group-hover:text-cyan-600"
                  )} />
                  <span className="truncate">{link.name}</span>
                </span>
                {isLocked && <Lock className="h-3.5 w-3.5 shrink-0 text-slate-400" />}
              </Link>
            )
          })}
        </nav>
      </div>

      {/* Bottom Actions */}
      <div className="p-3 border-t border-slate-200 bg-slate-50 mt-auto shrink-0">
        <button
          type="button"
          onClick={async () => {
            try {
              const refreshToken = localStorage.getItem('refreshToken');
              await api.post('/api/auth/logout', refreshToken ? { refreshToken } : {});
            } catch {
              // Ensure local session clears even if offline
            } finally {
              clearAuthTokens();
              window.location.href = '/auth/login';
            }
          }}
          className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium text-slate-600 border border-transparent hover:bg-red-50 hover:border-red-100 hover:text-red-600 transition-all duration-300 group"
        >
          <LogOut className="h-4 w-4 shrink-0 text-slate-400 group-hover:text-red-500 transition-colors" />
          <span className="truncate">Logout</span>
        </button>
      </div>
    </div>
  )
}

export default Sidebar
