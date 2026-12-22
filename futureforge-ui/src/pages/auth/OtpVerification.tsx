import React, { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { InputOTP, InputOTPGroup, InputOTPSlot } from '@/components/ui/input-otp'
import { motion } from 'framer-motion'
import { MailCheck, ArrowRight } from 'lucide-react'
import { toast } from 'sonner'
import api, { getApiErrorMessage, setAuthTokens } from '@/lib/api'
import { setRecruiterAuthTokens } from '@/lib/recruiterApi'

interface OtpRouteState {
  email?: string;
  fullName?: string;
  password?: string;
  portal?: 'STUDENT' | 'RECRUITER';
}

export const OtpVerification = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const state = (location.state as OtpRouteState | null) || null;
  const email = state?.email || '';

  const [otp, setOtp] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [isResending, setIsResending] = useState(false);
  const [cooldownSeconds, setCooldownSeconds] = useState(60);

  useEffect(() => {
    if (!email) {
      navigate('/auth/register', { replace: true });
    }
  }, [email, navigate]);

  useEffect(() => {
    if (cooldownSeconds <= 0) return;
    const timer = window.setTimeout(() => setCooldownSeconds((c) => c - 1), 1000);
    return () => window.clearTimeout(timer);
  }, [cooldownSeconds]);

  const handleVerify = async (e: React.FormEvent) => {
    e.preventDefault();
    if (otp.length !== 6 || !email) return;

    setIsLoading(true);
    try {
      const isRecruiter = state?.portal === 'RECRUITER';
      const payload: Record<string, string> = {
        email,
        otp,
        fullName: state?.fullName || '',
        password: state?.password || '',
        confirmPassword: state?.password || '',
      };
      if (isRecruiter) {
        payload.portal = 'RECRUITER';
      }

      const response = await api.post('/api/auth/verify-otp', payload);

      const { token, refreshToken } = response.data.data;
      if (token) {
        if (isRecruiter) {
          setRecruiterAuthTokens(token, refreshToken);
          toast.success('Recruiter account verified! Welcome to your isolated portal.');
          navigate('/recruiter', { replace: true });
          return;
        }
        setAuthTokens(token, refreshToken);
      }

      toast.success('Account verified! Please calibrate your profile to unlock all modules.');
      navigate('/profile', { replace: true });
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Invalid or expired verification code. Please try again.'));
    } finally {
      setIsLoading(false);
    }
  };

  const handleResendCode = async () => {
    if (!email || cooldownSeconds > 0 || isResending) return;
    setIsResending(true);
    try {
      await api.post('/api/auth/send-otp', { email });
      toast.success('A new verification code has been sent.');
      setCooldownSeconds(60);
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Unable to resend code right now.'));
    } finally {
      setIsResending(false);
    }
  };

  return (
    <div className="relative min-h-screen w-full bg-slate-50 flex items-center justify-center p-4 sm:p-8 overflow-hidden font-sans">
      <div className="absolute top-[20%] left-[20%] w-[40%] h-[40%] rounded-full bg-cyan-400/20 blur-[120px] mix-blend-multiply animate-pulse duration-10000"></div>
      <div className="absolute bottom-[20%] right-[20%] w-[40%] h-[40%] rounded-full bg-teal-400/20 blur-[120px] mix-blend-multiply animate-pulse duration-10000" style={{ animationDelay: '2s' }}></div>

      <div className="relative w-full max-w-md bg-white/80 backdrop-blur-2xl border border-slate-200 rounded-[2.5rem] shadow-[0_0_80px_-20px_rgba(6,182,212,0.15)] overflow-hidden">
        <div className="p-8 sm:p-10 flex flex-col items-center justify-center relative z-10 text-center">
          <motion.div
            initial={{ opacity: 0, scale: 0.8 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ duration: 0.5, type: 'spring' }}
            className="mb-8"
          >
            <div className="relative flex items-center justify-center w-20 h-20 rounded-full bg-cyan-50 border border-cyan-100 shadow-xl mx-auto">
              <MailCheck className="w-10 h-10 text-cyan-500" />
              <div className="absolute top-0 right-0 w-4 h-4 bg-cyan-500 rounded-full border-2 border-white animate-ping"></div>
              <div className="absolute top-0 right-0 w-4 h-4 bg-cyan-500 rounded-full border-2 border-white"></div>
            </div>
          </motion.div>

          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 0.1 }}
            className="w-full"
          >
            <h1 className="text-3xl font-extrabold text-slate-900 mb-2 tracking-tight">Check your email</h1>
            <p className="text-slate-500 mb-8 text-sm px-4">
              We've sent a 6-digit verification code to <br />
              <strong className="text-cyan-600 font-medium">{email || 'your email'}</strong>
            </p>
          </motion.div>

          <motion.form
            className="w-full space-y-8 flex flex-col items-center"
            onSubmit={handleVerify}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 0.2 }}
          >
            <div className="bg-slate-50 p-2 rounded-2xl border border-slate-200">
              <InputOTP maxLength={6} value={otp} onChange={setOtp}>
                <InputOTPGroup className="gap-2">
                  <InputOTPSlot index={0} className="w-12 h-14 text-xl font-bold bg-white border-slate-200 text-slate-900 rounded-xl focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500" />
                  <InputOTPSlot index={1} className="w-12 h-14 text-xl font-bold bg-white border-slate-200 text-slate-900 rounded-xl focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500" />
                  <InputOTPSlot index={2} className="w-12 h-14 text-xl font-bold bg-white border-slate-200 text-slate-900 rounded-xl focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500" />
                </InputOTPGroup>
                <div className="mx-2 text-slate-400">-</div>
                <InputOTPGroup className="gap-2">
                  <InputOTPSlot index={3} className="w-12 h-14 text-xl font-bold bg-white border-slate-200 text-slate-900 rounded-xl focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500" />
                  <InputOTPSlot index={4} className="w-12 h-14 text-xl font-bold bg-white border-slate-200 text-slate-900 rounded-xl focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500" />
                  <InputOTPSlot index={5} className="w-12 h-14 text-xl font-bold bg-white border-slate-200 text-slate-900 rounded-xl focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500" />
                </InputOTPGroup>
              </InputOTP>
            </div>

            <Button
              type="submit"
              disabled={isLoading || otp.length !== 6}
              className="w-full h-11 group"
            >
              {isLoading ? 'Verifying...' : 'Verify Account'}
              {!isLoading && <ArrowRight className="ml-2 w-5 h-5 group-hover:translate-x-1 transition-transform" />}
            </Button>
          </motion.form>

          <motion.div
            className="mt-8 text-center text-sm text-slate-500 flex flex-col items-center gap-4 w-full"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ duration: 0.5, delay: 0.4 }}
          >
            <div>
              Didn't receive the code?{' '}
              <button
                type="button"
                onClick={handleResendCode}
                disabled={cooldownSeconds > 0 || isResending}
                className="text-cyan-600 hover:text-cyan-500 font-medium transition-colors disabled:text-slate-400 disabled:cursor-not-allowed"
              >
                {isResending
                  ? 'Sending...'
                  : cooldownSeconds > 0
                    ? `Resend in ${cooldownSeconds}s`
                    : 'Resend code'}
              </button>
            </div>

            <div className="w-full border-t border-slate-200 pt-4">
              <Link to="/auth/login" className="text-slate-400 hover:text-slate-600 transition-colors text-xs font-medium uppercase tracking-wider">
                Back to login
              </Link>
            </div>
          </motion.div>
        </div>
      </div>
    </div>
  );
};

export default OtpVerification;
