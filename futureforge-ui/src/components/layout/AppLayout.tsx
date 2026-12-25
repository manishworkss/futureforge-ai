import React, { useCallback, useEffect, useRef, useState } from 'react'
import { Outlet, Link, useLocation, useNavigate } from 'react-router-dom'
import { motion } from 'framer-motion'
import { Sidebar } from './Sidebar'
import { Avatar, AvatarFallback } from '@/components/ui/avatar'
import { Bell, Search, Menu, Compass, Target, MessageSquare, User, Sparkles, Lock, Loader2 } from 'lucide-react'
import { Sheet, SheetContent, SheetTrigger } from '@/components/ui/sheet'
import { toast } from 'sonner'
import { cn } from '@/lib/utils'
import api from '@/lib/api'
import {
  getProfileCalibration,
  PROFILE_UPDATED_EVENT,
  type ProfileCalibrationStatus,
} from '@/lib/profileCalibration'
import { ProfileLockGate } from '@/components/shared/ProfileLockGate'
import {
  JOURNEY_UPDATED_EVENT,
  journeyApi,
  type JourneyStatus,
} from '@/lib/journeyApi'

function computeInitials(fullName?: string): string {
  if (!fullName || !fullName.trim()) return 'FF';
  const parts = fullName.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export const AppLayout = () => {
  const [isMobileMenuOpen, setIsMobileMenuOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [userInitials, setUserInitials] = useState('FF');
  const [userName, setUserName] = useState('');
  const [isProfileLoading, setIsProfileLoading] = useState(true);
  const [calibration, setCalibration] = useState<ProfileCalibrationStatus>(() => getProfileCalibration(null));
  const [journeyStatus, setJourneyStatus] = useState<JourneyStatus | null>(null);
  const location = useLocation();
  const navigate = useNavigate();
  const mainRef = useRef<HTMLElement>(null);
  const layoutRef = useRef<HTMLDivElement>(null);

  const loadCalibration = useCallback(async () => {
    try {
      const res = await api.get('/api/profile');
      const data = res.data?.data ?? res.data;
      setCalibration(getProfileCalibration(data));
      journeyApi.getStatus().then(setJourneyStatus).catch(() => {});
    } catch {
      setCalibration(getProfileCalibration(null));
    } finally {
      setIsProfileLoading(false);
    }
  }, []);

  useEffect(() => {
    window.scrollTo({ top: 0, left: 0, behavior: 'auto' });
    if (layoutRef.current) layoutRef.current.scrollTop = 0;
    if (mainRef.current) mainRef.current.scrollTop = 0;
  }, [location.pathname, location.search]);

  useEffect(() => {
    const token = localStorage.getItem('accessToken');
    if (!token) {
      navigate('/auth/login', { replace: true });
      return;
    }

    let cancelled = false;
    api.get('/api/auth/me')
      .then((res) => {
        if (cancelled) return;
        const name = res.data?.data?.fullName || '';
        setUserName(name);
        setUserInitials(computeInitials(name));
      })
      .catch(() => {
        // 401 handled cleanly by Axios interceptor
      });

    queueMicrotask(() => {
      if (!cancelled) {
        void loadCalibration();
      }
    });

    const onProfileUpdated = () => {
      void loadCalibration();
    };
    const onJourneyUpdated = () => {
      journeyApi.getStatus().then(setJourneyStatus).catch(() => {});
    };
    window.addEventListener(PROFILE_UPDATED_EVENT, onProfileUpdated);
    window.addEventListener(JOURNEY_UPDATED_EVENT, onJourneyUpdated);

    return () => {
      cancelled = true;
      window.removeEventListener(PROFILE_UPDATED_EVENT, onProfileUpdated);
      window.removeEventListener(JOURNEY_UPDATED_EVENT, onJourneyUpdated);
    };
  }, [navigate, loadCalibration]);

  const isAlwaysUnlocked =
    location.pathname.startsWith('/profile') || location.pathname.startsWith('/chat');
  const isFullHeightPage = location.pathname.startsWith('/chat');

  const routeLabel = location.pathname.startsWith('/journey/initial-assessment')
    ? '02 · Initial Assessment'
    : location.pathname.startsWith('/journey/domains')
      ? '03 · Domain Selection'
      : location.pathname.startsWith('/journey/roadmap')
        ? '04 · Personalized Roadmap'
        : location.pathname.startsWith('/journey/learn')
          ? '05 · Learning Workspace'
          : location.pathname.startsWith('/journey/assessments')
            ? '06 · Assessments'
            : location.pathname.startsWith('/journey/final-certification')
              ? '07 · Final Certification'
              : location.pathname.startsWith('/journey/skill-report')
                ? '08 · Skill Report'
                : location.pathname.startsWith('/journey/opportunities')
                  ? '09 · Career Opportunities'
                  : location.pathname.startsWith('/domains')
                    ? 'Domain Matching'
                    : location.pathname.startsWith('/analysis')
                      ? 'Career Analysis'
                      : location.pathname.startsWith('/roadmap/assessment')
                        ? 'Diagnostic Test'
                        : location.pathname.startsWith('/roadmap')
                          ? 'Roadmap'
                          : 'Dashboard';

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    navigate(`/analysis?domain=${encodeURIComponent(searchQuery.trim())}`);
    setSearchQuery('');
  };

  return (
    <div ref={layoutRef} className="fixed inset-0 flex w-full overflow-clip bg-white font-sans text-slate-900">
      <div className="absolute top-[-10%] right-[-5%] w-[40%] h-[40%] rounded-full bg-cyan-400/20 blur-[120px] mix-blend-multiply animate-pulse duration-10000 pointer-events-none z-0"></div>
      <div className="absolute bottom-[-10%] left-[-5%] w-[40%] h-[40%] rounded-full bg-teal-400/20 blur-[120px] mix-blend-multiply animate-pulse duration-10000 pointer-events-none z-0" style={{ animationDelay: '2s' }}></div>

      <Sidebar
        className="hidden md:flex"
        isProfileCalibrated={isProfileLoading || calibration.isCalibrated}
        journeyStatus={journeyStatus}
      />

      <div className="relative z-10 flex-1 flex flex-col min-w-0 min-h-0 bg-transparent h-full">
        <header className="relative z-40 flex h-16 shrink-0 items-center justify-between gap-3 border-b border-slate-200 bg-white/95 backdrop-blur-xl px-3 sm:px-6 lg:px-8 shadow-sm">
          <div className="flex items-center gap-2 sm:gap-3">
            <div className="md:hidden flex items-center">
              <Sheet open={isMobileMenuOpen} onOpenChange={setIsMobileMenuOpen}>
                <SheetTrigger className="flex items-center gap-1.5 px-2.5 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 border border-slate-200/80 text-slate-900 font-semibold text-xs shadow-sm transition-all active:scale-95">
                  <Menu className="w-4 h-4 text-cyan-600" />
                  <span>Menu</span>
                </SheetTrigger>
                <SheetContent side="left" className="p-0 w-64 border-r-0">
                  <Sidebar
                    className="w-full h-full border-r-0"
                    isProfileCalibrated={isProfileLoading || calibration.isCalibrated}
                    journeyStatus={journeyStatus}
                    onNavigate={() => setIsMobileMenuOpen(false)}
                  />
                </SheetContent>
              </Sheet>
            </div>

            <Link to="/" className="md:hidden flex items-center gap-2 font-bold text-slate-900">
              <img src="/logo-brand.png?v=2" alt="FutureForge AI" className="h-7 w-auto object-contain" />
            </Link>
          </div>

          <form onSubmit={handleSearch} className="hidden md:flex items-center gap-2 px-3 py-1.5 rounded-full bg-slate-100 border border-slate-200 w-64 focus-within:border-cyan-500/50 transition-colors">
            <Search className="w-4 h-4 text-slate-400 shrink-0" />
            <input
              type="text"
              placeholder="Search or ask AI..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="bg-transparent border-0 focus:outline-none text-sm text-slate-900 placeholder:text-slate-400 w-full"
            />
          </form>

          <div className="flex items-center gap-3 sm:gap-5">
            <button
              type="button"
              onClick={() => toast.info('System Telemetry: Neural AI engine & database services are online.')}
              className="relative text-slate-500 hover:text-cyan-500 transition-colors p-1"
              title="Notifications"
            >
              <Bell className="h-5 w-5" />
              <span className="absolute top-0 right-0 w-2 h-2 rounded-full bg-teal-500 border-2 border-white"></span>
            </button>
            <div className="hidden sm:block w-px h-6 bg-slate-200"></div>
            <Link to="/profile" title={userName ? `${userName} — View Profile` : 'View Profile'}>
              <Avatar className="h-8 w-8 sm:h-9 sm:w-9 cursor-pointer border border-cyan-500/30 hover:border-cyan-500 transition-colors shadow-[0_0_10px_rgba(6,182,212,0.2)]">
                <AvatarFallback className="bg-cyan-600 text-white text-xs font-bold">{userInitials}</AvatarFallback>
              </Avatar>
            </Link>
          </div>
        </header>

        <main
          ref={mainRef}
          className={cn(
            'flex-1 min-h-0 overflow-x-hidden custom-scrollbar relative z-10 [-webkit-overflow-scrolling:touch] pb-20 md:pb-0',
            isFullHeightPage ? 'overflow-hidden' : 'overflow-y-auto'
          )}
        >
          {!isAlwaysUnlocked && isProfileLoading ? (
            <div className="flex items-center justify-center min-h-[60vh]">
              <Loader2 className="h-6 w-6 animate-spin text-cyan-600" />
            </div>
          ) : !isAlwaysUnlocked && !calibration.isCalibrated ? (
            <ProfileLockGate pageLabel={routeLabel} calibration={calibration} />
          ) : (
            <motion.div
              key={location.pathname}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.22, ease: 'easeOut' }}
              className={isFullHeightPage ? 'h-full min-h-0 flex flex-col' : 'min-h-full'}
            >
              <Outlet />
            </motion.div>
          )}
        </main>

        <nav className="md:hidden fixed bottom-0 left-0 right-0 z-50 flex items-center justify-around bg-white/95 backdrop-blur-xl border-t border-slate-200 py-2 px-1 shadow-[0_-4px_16px_rgba(0,0,0,0.06)]">
          {[
            { name: 'Profile', href: '/profile', icon: User, alwaysUnlocked: true },
            { name: 'Domains', href: '/journey/domains', icon: Sparkles, alwaysUnlocked: false },
            { name: 'Roadmap', href: '/journey/roadmap', icon: Compass, alwaysUnlocked: false },
            { name: 'Learn', href: '/journey/learn', icon: Target, alwaysUnlocked: false },
            { name: 'Mentor', href: '/chat', icon: MessageSquare, alwaysUnlocked: true },
          ].map((item) => {
            const Icon = item.icon;
            const isActive =
              item.href === '/roadmap'
                ? location.pathname === '/roadmap'
                : location.pathname.startsWith(item.href);
            const isLocked = !item.alwaysUnlocked && !isProfileLoading && !calibration.isCalibrated;
            return (
              <Link
                key={item.name}
                to={item.href}
                className={cn(
                  'relative flex flex-col items-center justify-center py-1 px-2 rounded-xl transition-all',
                  isActive ? 'text-cyan-600 font-bold scale-105' : isLocked ? 'text-slate-400' : 'text-slate-500 hover:text-slate-900'
                )}
              >
                <div className={cn('relative p-1.5 rounded-xl', isActive && 'bg-cyan-50')}>
                  <Icon className={cn('w-5 h-5', isActive && 'text-cyan-600')} />
                  {isLocked && <Lock className="w-2.5 h-2.5 absolute -top-0.5 -right-0.5 text-slate-500" />}
                </div>
                <span className="text-[11px] font-medium mt-0.5 tracking-tight whitespace-nowrap">{item.name}</span>
              </Link>
            );
          })}
        </nav>
      </div>
    </div>
  );
};

export default AppLayout;
