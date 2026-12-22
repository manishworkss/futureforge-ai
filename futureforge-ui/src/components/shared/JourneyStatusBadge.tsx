import {
  Award,
  CheckCircle2,
  Clock,
  Lock,
  PlayCircle,
  AlertTriangle,
  CircleDot,
} from 'lucide-react';
import { cn } from '@/lib/utils';
import type { JourneyState } from '@/lib/journeyApi';

const STATE_CONFIG: Record<
  JourneyState,
  { label: string; classes: string; icon: typeof Lock }
> = {
  LOCKED: {
    label: 'Locked',
    classes: 'bg-slate-100 text-slate-500 border-slate-200',
    icon: Lock,
  },
  AVAILABLE: {
    label: 'Available',
    classes: 'bg-cyan-50 text-cyan-800 border-cyan-200',
    icon: CircleDot,
  },
  IN_PROGRESS: {
    label: 'In Progress',
    classes: 'bg-blue-50 text-blue-700 border-blue-200',
    icon: PlayCircle,
  },
  ASSESSMENT_PENDING: {
    label: 'Assessment Pending',
    classes: 'bg-amber-50 text-amber-800 border-amber-200',
    icon: Clock,
  },
  REVISION_REQUIRED: {
    label: 'Revision Required',
    classes: 'bg-rose-50 text-rose-700 border-rose-200',
    icon: AlertTriangle,
  },
  COMPLETED: {
    label: 'Completed',
    classes: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    icon: CheckCircle2,
  },
  CERTIFIED: {
    label: 'Certified',
    classes: 'bg-teal-50 text-teal-800 border-teal-300',
    icon: Award,
  },
};

export function JourneyStatusBadge({
  state,
  compact = false,
  className,
}: {
  state?: JourneyState | string;
  compact?: boolean;
  className?: string;
}) {
  const key = (state && state in STATE_CONFIG ? state : 'AVAILABLE') as JourneyState;
  const cfg = STATE_CONFIG[key];
  const Icon = cfg.icon;

  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-full border font-semibold whitespace-nowrap',
        compact ? 'px-1.5 py-0.5 text-[10px]' : 'px-2.5 py-0.5 text-xs',
        cfg.classes,
        className
      )}
    >
      <Icon className={compact ? 'h-2.5 w-2.5 shrink-0' : 'h-3 w-3 shrink-0'} />
      <span>{cfg.label}</span>
    </span>
  );
}
