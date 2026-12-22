import { Link } from 'react-router-dom';
import { Lock, ArrowRight, CheckCircle2, Circle, MessageSquare } from 'lucide-react';
import { Button } from '@/components/ui/button';
import {
  UNCALIBRATED_PROFILE_MESSAGE,
  type ProfileCalibrationStatus,
} from '@/lib/profileCalibration';

interface ProfileLockGateProps {
  pageLabel: string;
  calibration: ProfileCalibrationStatus;
}

export const ProfileLockGate = ({ pageLabel, calibration }: ProfileLockGateProps) => {
  const items = [
    { label: 'Education', done: calibration.hasEducation },
    { label: 'Skills', done: calibration.hasSkills },
    { label: 'Interests', done: calibration.hasInterests },
    { label: 'Career Goal', done: calibration.hasCareerGoal },
  ];

  return (
    <div className="p-4 sm:p-6 lg:p-8 max-w-3xl mx-auto flex items-center justify-center min-h-[70vh]">
      <div className="w-full rounded-2xl border border-slate-200 bg-white p-6 sm:p-8 shadow-sm space-y-6">
        <div className="flex items-start gap-4">
          <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-cyan-50 border border-cyan-200 text-cyan-700">
            <Lock className="h-5 w-5" />
          </div>
          <div className="space-y-1.5">
            <span className="inline-block text-xs font-bold uppercase tracking-wider text-cyan-700">
              {pageLabel} · Locked
            </span>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              Calibrate Your Neural Profile First
            </h1>
          </div>
        </div>

        <p className="text-sm sm:text-base leading-relaxed text-slate-600 bg-slate-50 border-l-4 border-cyan-600 rounded-r-lg p-4">
          {UNCALIBRATED_PROFILE_MESSAGE}
        </p>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          {items.map((item) => (
            <div
              key={item.label}
              className={`flex items-center gap-2 rounded-lg border px-3 py-2.5 text-xs font-semibold ${
                item.done
                  ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
                  : 'border-slate-200 bg-white text-slate-600'
              }`}
            >
              {item.done ? (
                <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />
              ) : (
                <Circle className="h-4 w-4 text-slate-300 shrink-0" />
              )}
              <span className="truncate">{item.label}</span>
            </div>
          ))}
        </div>

        <div className="flex flex-col sm:flex-row gap-3 pt-1">
          <Link to="/profile" className="w-full sm:w-auto">
            <Button className="w-full sm:w-auto">
              Complete Profile <ArrowRight className="h-4 w-4" />
            </Button>
          </Link>
          <Link to="/chat" className="w-full sm:w-auto">
            <Button variant="outline" className="w-full sm:w-auto">
              <MessageSquare className="h-4 w-4" /> Ask AI Mentor
            </Button>
          </Link>
        </div>
      </div>
    </div>
  );
};

export default ProfileLockGate;
