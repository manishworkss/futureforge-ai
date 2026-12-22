import React, { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Button } from '@/components/ui/button'
import { Switch } from '@/components/ui/switch'
import { Eye, EyeOff, Sparkles, ArrowRight, GraduationCap, Briefcase } from 'lucide-react'
import { motion } from 'framer-motion'
import { toast } from 'sonner'
import api, { getApiErrorMessage, setAuthTokens } from '@/lib/api'
import { setRecruiterAuthTokens } from '@/lib/recruiterApi'

export const Login = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const isRecruiter = searchParams.get('portal') === 'recruiter';
  const portalQuery = isRecruiter ? '?portal=recruiter' : '?portal=student';
  const [showPassword, setShowPassword] = useState(false);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [rememberMe, setRememberMe] = useState(false);
  const [noticeBanner, setNoticeBanner] = useState<string | null>(null);
  const shownNoticeRef = useRef<string | null>(null);

  useEffect(() => {
    const expired = searchParams.get('expired') === 'true';
    const stateError = (location.state as { error?: string } | null)?.error;
    const hashParams = new URLSearchParams(location.hash.replace(/^#/, ''));
    const hashError = hashParams.get('error');

    const resolvedNotice = stateError
      || hashError
      || (expired ? 'Your session has expired. Please sign in again.' : null);

    if (resolvedNotice && shownNoticeRef.current !== resolvedNotice) {
      shownNoticeRef.current = resolvedNotice;
      setNoticeBanner(resolvedNotice);
      toast.error(resolvedNotice);
    }
  }, [searchParams, location.state, location.hash]);

  const handleGoogleLogin = () => {
    const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';
    window.location.href = `${API_URL}/oauth2/authorization/google`;
  }

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsLoading(true);
    
    try {
      const response = await api.post('/api/auth/login', { email, password, rememberMe });
      const { token, refreshToken, user } = response.data.data;
      const role = user?.role as string | undefined;

      if (isRecruiter) {
        if (role && role !== 'RECRUITER') {
          toast.error('This account belongs to Student Workspace. Please sign in there.');
          return;
        }
        if (token) {
          setRecruiterAuthTokens(token, refreshToken);
          navigate('/recruiter', { replace: true });
        }
      } else {
        if (role === 'RECRUITER') {
          toast.error('This account belongs to Recruiter Portal. Please sign in there.');
          return;
        }
        if (token) {
          setAuthTokens(token, refreshToken);
          navigate('/dashboard', { replace: true });
        }
      }
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Invalid email or password.'));
    } finally {
      setIsLoading(false);
    }
  }

  return (
    <div className="relative min-h-screen w-full bg-slate-50 flex items-center justify-center p-3 sm:p-5 lg:p-6 font-sans">
      
      {/* Animated Background Gradients */}
      <div className="absolute top-[-10%] left-[-10%] w-[40%] h-[40%] rounded-full bg-cyan-400/20 blur-[120px] mix-blend-multiply animate-pulse duration-10000 pointer-events-none"></div>
      <div className="absolute bottom-[-10%] right-[-10%] w-[40%] h-[40%] rounded-full bg-teal-400/20 blur-[120px] mix-blend-multiply animate-pulse duration-10000 pointer-events-none" style={{ animationDelay: '2s' }}></div>
      <div className="absolute top-[20%] right-[10%] w-[20%] h-[30%] rounded-full bg-cyan-300/20 blur-[100px] mix-blend-multiply animate-pulse duration-10000 pointer-events-none" style={{ animationDelay: '4s' }}></div>

      <div className="relative w-full max-w-[1050px] bg-white/90 backdrop-blur-2xl border border-slate-200/90 rounded-[2rem] shadow-[0_10px_50px_-15px_rgba(6,182,212,0.15)] overflow-hidden flex flex-col lg:flex-row my-auto">
        
        {/* Left Side: Form Panel */}
        <div className="w-full lg:w-1/2 p-6 sm:p-8 lg:p-10 flex flex-col justify-center relative z-10">
          
          <motion.div 
            initial={{ opacity: 0, y: -20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5 }}
            className="mb-4"
          >
            <Link to="/" className="inline-block group">
              <img 
                src="/logo-brand.png?v=2" 
                alt="FutureForge AI" 
                className="h-9 sm:h-10 w-auto object-contain transition-transform duration-200 group-hover:scale-105" 
              />
            </Link>
          </motion.div>

          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 0.1 }}
          >
            <span className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-bold uppercase tracking-wider mb-2.5 ${isRecruiter ? 'border-slate-300 bg-slate-100 text-slate-700' : 'border-cyan-200 bg-cyan-50 text-cyan-700'}`}>
              {isRecruiter ? <Briefcase className="h-3.5 w-3.5" /> : <GraduationCap className="h-3.5 w-3.5" />}
              {isRecruiter ? 'Recruiter Portal' : 'Student Workspace'}
            </span>
            <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight">
              {isRecruiter ? 'Recruiter sign in' : 'Welcome back'}
            </h1>
            <p className="text-slate-500 mb-4 sm:mb-5 text-xs sm:text-sm">
              {isRecruiter
                ? 'Access verified candidate pipelines and direct interview scheduling.'
                : 'Enter your credentials to access your personalized AI workspace.'}
            </p>
          </motion.div>

          {noticeBanner && (
            <div
              role="alert"
              className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs sm:text-sm font-medium text-rose-700"
            >
              {noticeBanner}
            </div>
          )}

          <motion.form 
            className="space-y-3" 
            onSubmit={handleLogin}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 0.2 }}
          >
            <div className="space-y-1.5">
              <Label htmlFor="login" className="text-[11px] font-semibold text-slate-600 uppercase tracking-wider ml-1">Email Address</Label>
              <Input 
                id="login" 
                type="email" 
                placeholder="you@example.com" 
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                className="bg-white border-slate-200 text-slate-900 placeholder:text-slate-400 h-11 text-sm focus-visible:ring-cyan-500 rounded-lg transition-all"
              />
            </div>

            <div className="space-y-1.5">
              <div className="flex items-center justify-between ml-1">
                <Label htmlFor="password" className="text-[11px] font-semibold text-slate-600 uppercase tracking-wider">Password</Label>
                <Link to="/forgot-password" className="text-xs font-medium text-cyan-600 hover:text-cyan-500 transition-colors">
                  Forgot password?
                </Link>
              </div>
              <div className="relative">
                <Input 
                  id="password" 
                  type={showPassword ? "text" : "password"} 
                  placeholder="Enter your password" 
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  className="bg-white border-slate-200 text-slate-900 placeholder:text-slate-400 h-11 text-sm focus-visible:ring-cyan-500 rounded-lg pr-10 transition-all"
                />
                <button 
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 transition-colors"
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>

            <div className="flex items-center space-x-2.5 py-1">
              <Switch id="remember-me" checked={rememberMe} onCheckedChange={setRememberMe} className="data-[state=checked]:bg-cyan-500 border-slate-200" />
              <Label htmlFor="remember-me" className="text-xs text-slate-600 cursor-pointer">Remember me for 30 days</Label>
            </div>

            <Button type="submit" disabled={isLoading} className="w-full h-11 group">
              {isLoading ? 'Authenticating...' : 'Sign in to workspace'}
              {!isLoading && <ArrowRight className="ml-2 w-4 h-4 group-hover:translate-x-1 transition-transform" />}
            </Button>

            {!isRecruiter && (
              <>
                <div className="relative flex items-center py-2.5">
                  <div className="flex-grow border-t border-slate-200"></div>
                  <span className="flex-shrink-0 mx-3 text-slate-400 text-[10px] uppercase tracking-widest font-medium">Or continue with</span>
                  <div className="flex-grow border-t border-slate-200"></div>
                </div>

                <Button 
                  type="button" 
                  variant="outline" 
                  onClick={handleGoogleLogin} 
                  className="w-full h-11 bg-white hover:bg-slate-50 border-slate-200 text-slate-700 hover:text-slate-900 rounded-lg text-xs sm:text-sm font-semibold transition-all flex items-center justify-center gap-2.5 shadow-2xs"
                >
                  <svg className="w-4 h-4" viewBox="0 0 24 24">
                    <path fill="currentColor" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" />
                    <path fill="currentColor" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" />
                    <path fill="currentColor" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" />
                    <path fill="currentColor" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" />
                  </svg>
                  Sign in with Google
                </Button>
              </>
            )}
          </motion.form>

          <motion.div 
            className="mt-4 text-center text-xs sm:text-sm font-medium text-slate-500"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ duration: 0.5, delay: 0.4 }}
          >
            Don't have an account?{' '}
            <Link to={`/auth/register${portalQuery}`} className="text-cyan-600 hover:text-cyan-500 hover:underline transition-colors font-semibold">
              Create one now
            </Link>
            <div className="mt-2">
              <Link
                to={isRecruiter ? '/auth/login?portal=student' : '/auth/login?portal=recruiter'}
                className="text-xs text-slate-400 hover:text-cyan-700 transition-colors"
              >
                {isRecruiter ? 'Switch to Student Workspace →' : 'Hiring? Open Recruiter Portal →'}
              </Link>
            </div>
          </motion.div>
        </div>

        {/* Right Side: Visual Showcase */}
        <div className="hidden lg:flex w-1/2 relative bg-slate-50/70 border-l border-slate-200 overflow-hidden items-center justify-center p-8 lg:p-10">
          {/* Abstract Grid Background */}
          <div className="absolute inset-0 bg-[linear-gradient(to_right,#06b6d412_1px,transparent_1px),linear-gradient(to_bottom,#06b6d412_1px,transparent_1px)] bg-[size:24px_24px]"></div>
          
          <div className="relative z-10 w-full max-w-sm">
            <motion.div
              initial={{ opacity: 0, scale: 0.95 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ duration: 0.6, delay: 0.2 }}
            >
              <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-cyan-100/60 border border-cyan-200 text-cyan-800 text-xs font-semibold mb-4">
                <Sparkles className="w-3.5 h-3.5 text-cyan-600" /> AI-Powered Career Growth
              </div>
              <h2 className="text-3xl font-extrabold text-slate-900 mb-3 leading-tight">Your intelligent <br/><span className="text-transparent bg-clip-text bg-gradient-to-r from-cyan-600 to-teal-500">career co-pilot</span></h2>
              
              <div className="space-y-3 mt-6">
                {[
                  { title: 'Personalized roadmaps', desc: 'Step-by-step guides tailored to your exact dream role.' },
                  { title: 'Real-time skill analysis', desc: 'Identify gaps and learn exactly what matters.' },
                  { title: '24/7 AI Mentorship', desc: 'Get unstuck instantly with your dedicated AI guide.' }
                ].map((item, i) => (
                  <motion.div 
                    key={i}
                    initial={{ opacity: 0, x: 20 }}
                    animate={{ opacity: 1, x: 0 }}
                    transition={{ duration: 0.5, delay: 0.3 + (i * 0.1) }}
                    className="flex gap-3.5 items-start p-3.5 rounded-xl bg-white border border-slate-200/80 shadow-2xs hover:border-cyan-200 transition-all"
                  >
                    <div className="mt-1.5 w-2 h-2 rounded-full bg-cyan-500 shrink-0 shadow-[0_0_8px_rgba(6,182,212,0.5)]"></div>
                    <div>
                      <h3 className="text-slate-900 font-bold text-xs sm:text-sm">{item.title}</h3>
                      <p className="text-slate-500 text-xs mt-0.5 leading-relaxed">{item.desc}</p>
                    </div>
                  </motion.div>
                ))}
              </div>
            </motion.div>
          </div>
          
          {/* Decorative glowing sphere */}
          <motion.div 
            animate={{ 
              y: [0, -20, 0],
              scale: [1, 1.05, 1]
            }}
            transition={{ 
              duration: 8, 
              repeat: Infinity,
              ease: "easeInOut" 
            }}
            className="absolute top-1/4 -right-20 w-64 h-64 bg-gradient-to-br from-cyan-400/25 to-teal-500/25 rounded-full blur-3xl pointer-events-none"
          ></motion.div>
        </div>

      </div>
    </div>
  )
}

export default Login
