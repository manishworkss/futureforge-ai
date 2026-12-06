import React, { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Button } from '@/components/ui/button'
import { InputOTP, InputOTPGroup, InputOTPSlot } from '@/components/ui/input-otp'
import { motion } from 'framer-motion'
import { ArrowRight, KeyRound, MailCheck } from 'lucide-react'
import { toast } from 'sonner'
import api, { getApiErrorMessage } from '@/lib/api'

export const ForgotPassword = () => {
  const navigate = useNavigate();
  const [step, setStep] = useState<'email' | 'reset'>('email');
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [isLoading, setIsLoading] = useState(false);

  const handleRequestCode = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsLoading(true);
    try {
      await api.post('/api/auth/forgot-password', { email: email.trim() });
      toast.success('If an account exists for that email, a reset code has been sent.');
      setStep('reset');
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to request password reset code.'));
    } finally {
      setIsLoading(false);
    }
  };

  const handleResetPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (otp.length !== 6) {
      toast.error('Please enter the 6-digit verification code.');
      return;
    }
    if (newPassword.length < 6) {
      toast.error('Password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      toast.error('Passwords do not match.');
      return;
    }

    setIsLoading(true);
    try {
      await api.post('/api/auth/reset-password', {
        email: email.trim(),
        otp,
        newPassword,
        confirmPassword,
      });
      toast.success('Password updated successfully! Please sign in.');
      navigate('/auth/login', { replace: true });
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Failed to reset password. Check your code and try again.'));
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="relative min-h-screen w-full bg-slate-50 flex items-center justify-center p-4 sm:p-8 font-sans">
      <div className="absolute top-[15%] left-[15%] w-[35%] h-[35%] rounded-full bg-cyan-400/20 blur-[120px] pointer-events-none" />
      <div className="absolute bottom-[15%] right-[15%] w-[35%] h-[35%] rounded-full bg-teal-400/20 blur-[120px] pointer-events-none" />

      <div className="relative w-full max-w-md bg-white/90 backdrop-blur-2xl border border-slate-200 rounded-[2rem] shadow-[0_10px_50px_-15px_rgba(6,182,212,0.15)] p-8">
        <motion.div
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          className="text-center mb-6"
        >
          <div className="w-14 h-14 mx-auto mb-4 rounded-2xl bg-cyan-50 border border-cyan-100 flex items-center justify-center">
            {step === 'email' ? (
              <KeyRound className="w-7 h-7 text-cyan-600" />
            ) : (
              <MailCheck className="w-7 h-7 text-cyan-600" />
            )}
          </div>
          <h1 className="text-2xl font-extrabold text-slate-900">
            {step === 'email' ? 'Reset your password' : 'Enter verification code'}
          </h1>
          <p className="text-sm text-slate-500 mt-1">
            {step === 'email'
              ? 'We will send a 6-digit verification code to your registered email.'
              : `Enter the 6-digit code sent to ${email} and choose a new password.`}
          </p>
        </motion.div>

        {step === 'email' ? (
          <form onSubmit={handleRequestCode} className="space-y-4">
            <div className="space-y-1.5">
              <Label htmlFor="reset-email" className="text-xs font-semibold text-slate-600 uppercase tracking-wider">
                Email Address
              </Label>
              <Input
                id="reset-email"
                type="email"
                required
                placeholder="you@example.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="h-11 bg-white border-slate-200"
              />
            </div>

            <Button
              type="submit"
              disabled={isLoading}
              className="w-full h-11 bg-cyan-600 hover:bg-cyan-500 text-white rounded-lg font-semibold"
            >
              {isLoading ? 'Sending code...' : <>Send Reset Code <ArrowRight className="ml-2 w-4 h-4" /></>}
            </Button>
          </form>
        ) : (
          <form onSubmit={handleResetPassword} className="space-y-4">
            <div className="flex justify-center bg-slate-50 p-3 rounded-xl border border-slate-200">
              <InputOTP maxLength={6} value={otp} onChange={setOtp}>
                <InputOTPGroup className="gap-1.5">
                  {[0, 1, 2, 3, 4, 5].map((idx) => (
                    <InputOTPSlot
                      key={idx}
                      index={idx}
                      className="w-10 h-12 text-lg font-bold bg-white border-slate-200 rounded-lg"
                    />
                  ))}
                </InputOTPGroup>
              </InputOTP>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="new-password" className="text-xs font-semibold text-slate-600 uppercase tracking-wider">
                New Password
              </Label>
              <Input
                id="new-password"
                type="password"
                required
                minLength={6}
                placeholder="Minimum 6 characters"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                className="h-11 bg-white border-slate-200"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="confirm-password" className="text-xs font-semibold text-slate-600 uppercase tracking-wider">
                Confirm New Password
              </Label>
              <Input
                id="confirm-password"
                type="password"
                required
                minLength={6}
                placeholder="Re-enter password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                className="h-11 bg-white border-slate-200"
              />
            </div>

            <Button
              type="submit"
              disabled={isLoading || otp.length !== 6}
              className="w-full h-11 bg-cyan-600 hover:bg-cyan-500 text-white rounded-lg font-semibold"
            >
              {isLoading ? 'Updating password...' : 'Update Password'}
            </Button>

            <button
              type="button"
              onClick={() => setStep('email')}
              className="w-full text-xs text-slate-500 hover:text-cyan-600 font-medium pt-1"
            >
              Use a different email
            </button>
          </form>
        )}

        <div className="mt-6 pt-4 border-t border-slate-200 text-center">
          <Link to="/auth/login" className="text-xs font-semibold text-cyan-600 hover:text-cyan-500 uppercase tracking-wider">
            Back to Sign In
          </Link>
        </div>
      </div>
    </div>
  );
};

export default ForgotPassword;
