import { useCallback, useEffect, useState } from 'react'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Progress } from '@/components/ui/progress'
import { Badge } from '@/components/ui/badge'
import { Target, Trophy, Clock, TrendingUp, Sparkles, Map, ArrowRight, MessageSquarePlus, HelpCircle, Lightbulb, Cpu, Compass, BrainCircuit, UserCheck, FileDown, Loader2 } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { motion } from 'framer-motion'
import { toast } from 'sonner'
import api, { getApiErrorMessage } from '@/lib/api'
import { journeyApi, type JourneyStatus } from '@/lib/journeyApi'
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle, SheetTrigger } from '@/components/ui/sheet'
import { FeedbackModule } from '@/components/shared/FeedbackModule'

interface RoadmapMilestoneSummary {
  id: number;
  weekNumber: number;
  title: string;
  description?: string;
  isCompleted: boolean;
}

interface RoadmapSummary {
  id: number;
  title?: string;
  targetRole: string;
  milestones: RoadmapMilestoneSummary[];
}

interface AnalysisSummary {
  id: number;
  analysisInput?: string;
  careerFitScore?: string;
}

interface ChatMessageSummary {
  id: number;
  role: string;
  content: string;
}

export const Dashboard = () => {
  const navigate = useNavigate();
  const [isLoading, setIsLoading] = useState(true);
  const [profileComplete, setProfileComplete] = useState(0);
  const [activeRoadmap, setActiveRoadmap] = useState<RoadmapSummary | null>(null);
  const [latestAnalysis, setLatestAnalysis] = useState<AnalysisSummary | null>(null);
  const [recentChat, setRecentChat] = useState<ChatMessageSummary[]>([]);
  const [journeyStatus, setJourneyStatus] = useState<JourneyStatus | null>(null);
  const [isExporting, setIsExporting] = useState(false);

  const fetchDashboardData = useCallback(async () => {
    try {
      try {
        const profileRes = await api.get('/api/profile');
        const p = profileRes.data?.data ?? profileRes.data;
        let score = 0;
        if (p?.bio) score += 20;
        if (p?.education) score += 20;
        if (p?.careerGoal) score += 20;
        if (p?.interests && p.interests.length > 0) score += 20;
        if (p?.skills && p.skills.length > 0) score += 20;
        setProfileComplete(score);
      } catch {
        // Profile may not be completed yet
      }

      try {
        const roadmapRes = await api.get('/api/roadmaps');
        if (roadmapRes.data.data && roadmapRes.data.data.length > 0) {
          const latestId = roadmapRes.data.data[0].id;
          const fullRoadmap = await api.get(`/api/roadmaps/${latestId}`);
          setActiveRoadmap(fullRoadmap.data.data);
        }
      } catch {
        // Optional widget data
      }

      try {
        const analysisRes = await api.get('/api/career/analyses');
        if (analysisRes.data.data && analysisRes.data.data.length > 0) {
          setLatestAnalysis(analysisRes.data.data[0]);
        }
      } catch {
        // Optional widget data
      }

      try {
        const js = await journeyApi.getStatus();
        setJourneyStatus(js);
      } catch {
        // Optional journey status summary
      }

      try {
        const sessionRes = await api.get('/api/chat/sessions');
        if (sessionRes.data.data && sessionRes.data.data.length > 0) {
          const recentSessionId = sessionRes.data.data[0].id;
          const msgRes = await api.get(`/api/chat/sessions/${recentSessionId}/messages`);
          if (msgRes.data.data) {
            setRecentChat(msgRes.data.data.slice(-3).reverse());
          }
        }
      } catch {
        // Optional widget data
      }
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchDashboardData();
  }, [fetchDashboardData]);

  if (isLoading) {
    return (
      <div className="space-y-8 p-6 lg:p-10 min-h-screen">
        <div>
          <Skeleton className="h-10 w-48 mb-3" />
          <Skeleton className="h-5 w-64" />
        </div>
        <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-3">
          <Skeleton className="h-40 w-full rounded-xl" />
          <Skeleton className="h-40 w-full rounded-xl" />
          <Skeleton className="h-40 w-full rounded-xl" />
        </div>
        <Skeleton className="h-96 w-full rounded-xl" />
      </div>
    );
  }

  let roadmapProgress = 0;
  let nextMilestone: RoadmapMilestoneSummary | undefined;
  if (activeRoadmap && activeRoadmap.milestones) {
    const completed = activeRoadmap.milestones.filter((m) => m.isCompleted).length;
    const total = activeRoadmap.milestones.length;
    roadmapProgress = total > 0 ? Math.round((completed / total) * 100) : 0;
    nextMilestone = activeRoadmap.milestones.find((m) => !m.isCompleted);
  }

  const handleDownloadReport = async () => {
    setIsExporting(true);
    try {
      toast.info("Generating certified AI Career Report PDF...");
      const response = await api.get('/api/export/career-report', { responseType: 'blob' });
      const url = window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }));
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', 'FutureForge_Career_Report.pdf');
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
      toast.success("Career Report downloaded successfully!");
    } catch (error) {
      toast.error(getApiErrorMessage(error, "Failed to download report. Ensure you have run a career analysis!"));
    } finally {
      setIsExporting(false);
    }
  };

  return (
    <div className="min-h-screen w-full bg-slate-50/50 p-4 lg:p-8 font-sans text-slate-900">
      
      <div className="max-w-7xl mx-auto space-y-8">
        
        <motion.div 
          initial={{ opacity: 0, y: -20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.5 }}
          className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-6"
        >
          <div>
            <h1 className="text-3xl font-bold tracking-tight text-slate-900 mb-2">Dashboard</h1>
            <p className="text-slate-500 text-base">Your personalized career overview and AI telemetry.</p>
          </div>
          <Button 
            onClick={handleDownloadReport} 
            disabled={isExporting}
          >
            {isExporting ? (
              <>
                <Loader2 className="w-4 h-4 mr-2 animate-spin" />
                Generating PDF...
              </>
            ) : (
              <>
                <FileDown className="w-4 h-4 mr-2" /> 
                Export AI Report
              </>
            )}
          </Button>
        </motion.div>

        {/* Active Learning Journey Progress Card */}
        {journeyStatus && (
          <motion.div
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.35 }}
            className="rounded-xl border border-cyan-200 bg-white p-5 flex flex-col md:flex-row md:items-center justify-between gap-4 shadow-xs"
          >
            <div className="space-y-1.5 flex-1">
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-[11px] font-bold uppercase tracking-wider text-cyan-700">
                  Student Learning Journey
                </span>
                {journeyStatus.selectedDomain && (
                  <Badge variant="outline" className="border-cyan-200 bg-cyan-50 text-cyan-800">
                    {journeyStatus.selectedDomain}
                  </Badge>
                )}
                {journeyStatus.initialLevel && (
                  <Badge variant="outline" className="border-slate-200 text-slate-700">
                    Baseline: {journeyStatus.initialScore}/30 ({journeyStatus.initialLevel})
                  </Badge>
                )}
              </div>
              <div className="flex items-center gap-3">
                <Progress value={journeyStatus.overallProgressPct} className="h-2 flex-1 max-w-md bg-slate-100 [&>div]:bg-cyan-600" />
                <span className="text-sm font-bold text-slate-900 tabular-nums">{journeyStatus.overallProgressPct}%</span>
              </div>
              <p className="text-xs text-slate-500">
                Milestones completed: {journeyStatus.completedSteps}/{journeyStatus.totalSteps}
                {journeyStatus.certified ? ` · Certified (${journeyStatus.certificateCode})` : ''}
              </p>
            </div>
            <Button onClick={() => navigate(journeyStatus.nextRoute)}>
              {journeyStatus.nextActionLabel} <ArrowRight className="w-4 h-4 ml-1" />
            </Button>
          </motion.div>
        )}

        {/* Quick Enterprise Launchpad */}
        <motion.div 
          initial={{ opacity: 0, y: 15 }} 
          animate={{ opacity: 1, y: 0 }} 
          transition={{ duration: 0.4, delay: 0.05 }}
          className="space-y-3"
        >
          <div className="flex items-center justify-between">
            <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500 flex items-center gap-2">
              <Sparkles className="w-3.5 h-3.5 text-cyan-600" />
              Engineering Suite Launchpad
            </h2>
            <span className="text-[11px] font-medium text-cyan-700 bg-cyan-50 border border-cyan-200/60 rounded-full px-2.5 py-0.5">
              100% Live AI Engine
            </span>
          </div>
          
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
            {[
              { title: "01 · Neural Profile", desc: "PDF resume parser", icon: UserCheck, to: "/profile", color: "from-amber-500 to-orange-500" },
              { title: "02 · Domain Match", desc: "Market fit & roles", icon: Compass, to: "/domains", color: "from-cyan-500 to-teal-500" },
              { title: "03 · Gap Analysis", desc: "4-pillar tech audit", icon: TrendingUp, to: "/analysis", color: "from-blue-500 to-indigo-500" },
              { title: "04 · Diagnostic Test", desc: "10 MCQs & compiler", icon: BrainCircuit, to: "/roadmap/assessment", color: "from-emerald-500 to-teal-600" },
              { title: "05 · Roadmaps", desc: "Curated blueprints", icon: Map, to: "/roadmap", color: "from-indigo-500 to-purple-500" },
              { title: "FutureForge AI Mentor", desc: "Staff engineer chat", icon: Sparkles, to: "/chat", color: "from-cyan-600 to-blue-600" },
            ].map((item, i) => {
              const Icon = item.icon;
              return (
                <Link
                  key={i}
                  to={item.to}
                  className="group relative p-3.5 rounded-xl bg-white border border-slate-200/90 hover:border-cyan-400 hover:shadow-md transition-all flex flex-col justify-between"
                >
                  <div className="flex items-center justify-between mb-2.5">
                    <div className={`w-8 h-8 rounded-lg bg-gradient-to-br ${item.color} text-white flex items-center justify-center shadow-xs group-hover:scale-105 transition-transform`}>
                      <Icon className="w-4 h-4" />
                    </div>
                    <ArrowRight className="w-3.5 h-3.5 text-slate-300 group-hover:text-cyan-600 group-hover:translate-x-0.5 transition-all" />
                  </div>
                  <div>
                    <h3 className="text-xs font-bold text-slate-900 group-hover:text-cyan-700 transition-colors">{item.title}</h3>
                    <p className="text-[10px] text-slate-500 mt-0.5 leading-tight">{item.desc}</p>
                  </div>
                </Link>
              );
            })}
          </div>
        </motion.div>

        {/* Top Metrics Row */}
        <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-3">
          
          <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5, delay: 0.1 }}>
            <Card className="hover:shadow-md transition-shadow h-full border-slate-200">
              <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
                <CardTitle className="text-sm font-medium text-slate-500 uppercase tracking-wider">
                  Profile Completion
                </CardTitle>
                <Trophy className="h-4 w-4 text-slate-400" />
              </CardHeader>
              <CardContent>
                <div className="text-3xl font-bold text-slate-900">{profileComplete}%</div>
                <Progress value={profileComplete} className="h-2 w-full mt-4 mb-3 bg-slate-100 [&>div]:bg-blue-600" />
                <Link to="/profile" className="text-xs font-medium text-blue-600 hover:underline inline-flex items-center">
                  {profileComplete === 100 ? "Profile complete" : "Update profile →"}
                </Link>
              </CardContent>
            </Card>
          </motion.div>

          <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5, delay: 0.2 }}>
            <Card className="hover:shadow-md transition-shadow h-full border-slate-200">
              <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
                <CardTitle className="text-sm font-medium text-slate-500 uppercase tracking-wider">
                  Market Readiness
                </CardTitle>
                <TrendingUp className="h-4 w-4 text-slate-400" />
              </CardHeader>
              <CardContent>
                <div className={`text-3xl font-bold ${latestAnalysis ? 'text-slate-900' : 'text-slate-400'}`}>
                  {latestAnalysis ? "Analyzed" : "Needs Analysis"}
                </div>
                <div className="mt-4 flex items-center space-x-2 text-sm text-slate-500">
                  <span className={`relative flex h-2.5 w-2.5`}>
                    {latestAnalysis && <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-blue-400 opacity-75"></span>}
                    <span className={`relative inline-flex rounded-full h-2.5 w-2.5 ${latestAnalysis ? 'bg-blue-500' : 'bg-slate-300'}`}></span>
                  </span>
                  <span>
                    {latestAnalysis ? <span className="text-blue-600 font-medium">Target: {latestAnalysis.analysisInput || 'Career Goal'}</span> : "Run analysis"}
                  </span>
                </div>
              </CardContent>
            </Card>
          </motion.div>

          <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5, delay: 0.3 }}>
            <Card className="hover:shadow-md transition-shadow h-full border-slate-200">
              <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
                <CardTitle className="text-sm font-medium text-slate-500 uppercase tracking-wider">
                  Progress
                </CardTitle>
                <Map className="h-4 w-4 text-slate-400" />
              </CardHeader>
              <CardContent>
                <div className={`text-3xl font-bold ${activeRoadmap ? 'text-slate-900' : 'text-slate-400'}`}>
                  {activeRoadmap ? `${roadmapProgress}%` : "---"}
                </div>
                <p className="mt-4 text-sm text-slate-500 truncate font-medium border-l-2 border-blue-400 pl-2">
                  {activeRoadmap ? `Working towards ${activeRoadmap.targetRole}` : "No active goal set"}
                </p>
              </CardContent>
            </Card>
          </motion.div>
        </div>

        <div className="grid gap-6 lg:grid-cols-7">
          
          {/* Active Roadmap Panel */}
          <motion.div className="col-span-1 lg:col-span-4 h-full" initial={{ opacity: 0, x: -20 }} animate={{ opacity: 1, x: 0 }} transition={{ duration: 0.6, delay: 0.4 }}>
            <Card className="h-full flex flex-col hover:shadow-md transition-shadow border-slate-200">
              <CardHeader className="pb-4">
                <div className="flex items-center gap-2 mb-1">
                  <Target className="h-5 w-5 text-blue-600" />
                  <CardTitle className="text-xl">Current Goal</CardTitle>
                </div>
                <CardDescription className="text-sm">
                  {activeRoadmap ? `Phase ${nextMilestone?.weekNumber || 'Complete'} of your ${activeRoadmap.targetRole} journey` : "No active roadmap. Create a new roadmap to get started."}
                </CardDescription>
              </CardHeader>
              <CardContent className="flex-1 flex flex-col pt-0">
                {activeRoadmap ? (
                  <div className="space-y-6 flex-1 flex flex-col justify-between mt-2">
                    <div className="bg-slate-50 rounded-lg p-5 border border-slate-100">
                      <div className="flex items-start justify-between gap-4 mb-2">
                        <h3 className="text-lg font-semibold text-slate-900 leading-tight">
                          {nextMilestone ? nextMilestone.title : "All Goals Completed!"}
                        </h3>
                        <Badge variant={nextMilestone ? "default" : "secondary"} className={`${nextMilestone ? 'bg-blue-100 text-blue-700 hover:bg-blue-100' : ''} whitespace-nowrap shadow-none`}>
                          {nextMilestone ? "IN PROGRESS" : "COMPLETED"}
                        </Badge>
                      </div>
                      <p className="text-sm text-slate-600">
                        {nextMilestone ? nextMilestone.description : "You have completed all objectives in this roadmap."}
                      </p>
                    </div>
                    
                    <div className="pt-2">
                      <div className="flex justify-between text-sm text-slate-600 mb-2">
                        <span>Overall Progress</span>
                        <span className="font-medium">{roadmapProgress}%</span>
                      </div>
                      <Progress value={roadmapProgress} className="h-2 bg-slate-100 [&>div]:bg-blue-600" />
                      
                      <Button onClick={() => navigate('/roadmap')} variant="outline" className="w-full mt-6 h-11 text-slate-700 font-medium">
                        View Full Roadmap <ArrowRight className="w-4 h-4 ml-2" />
                      </Button>
                    </div>
                  </div>
                ) : (
                  <div className="flex-1 flex flex-col items-center justify-center py-10 text-center">
                    <Map className="h-12 w-12 text-slate-200 mb-4" />
                    <p className="text-slate-500 mb-6">No active roadmap.</p>
                    <Button onClick={() => navigate('/roadmap')} className="px-8">
                      Explore Careers
                    </Button>
                  </div>
                )}
              </CardContent>
            </Card>
          </motion.div>

          {/* AI Activity Panel */}
          <motion.div className="col-span-1 lg:col-span-3 h-full" initial={{ opacity: 0, x: 20 }} animate={{ opacity: 1, x: 0 }} transition={{ duration: 0.6, delay: 0.5 }}>
            <Card className="h-full flex flex-col hover:shadow-md transition-shadow border-slate-200">
              <CardHeader className="pb-4">
                <div className="flex items-center gap-2 mb-1">
                  <Sparkles className="h-5 w-5 text-blue-600" />
                  <CardTitle className="text-xl">AI Mentor</CardTitle>
                </div>
                <CardDescription className="text-sm">
                  Recent messages with your AI Mentor
                </CardDescription>
              </CardHeader>
              <CardContent className="flex-1 flex flex-col pt-0">
                {recentChat.length > 0 ? (
                  <div className="space-y-4 flex-1 mt-2">
                    {recentChat.map((msg, i) => (
                      <div key={i} className="flex items-start gap-3 p-3 rounded-lg bg-slate-50 border border-slate-100">
                        <div className={`mt-0.5 flex-shrink-0 rounded-full p-1.5 ${msg.role !== 'USER' ? 'bg-blue-100 text-blue-600' : 'bg-slate-200 text-slate-600'}`}>
                          {msg.role !== 'USER' ? <Sparkles className="h-3 w-3" /> : <Clock className="h-3 w-3" />}
                        </div>
                        <div className="space-y-1 min-w-0 flex-1">
                          <p className="text-xs font-semibold text-slate-500">
                            {msg.role !== 'USER' ? 'FutureForge AI Mentor' : 'You'}
                          </p>
                          <p className="text-sm text-slate-700 line-clamp-2 leading-snug break-words">
                            {msg.content}
                          </p>
                        </div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="flex-1 flex flex-col items-center justify-center py-8 text-center mt-2">
                    <Sparkles className="h-10 w-10 text-slate-200 mb-4" />
                    <p className="text-slate-500 mb-4">No messages yet.</p>
                  </div>
                )}
                <div className="pt-6 mt-auto">
                  <Button onClick={() => navigate('/chat')} className="w-full">
                    Start Chatting
                  </Button>
                </div>
              </CardContent>
            </Card>
          </motion.div>
        </div>

        {/* Dashboard Footer & AI Support Hub */}
        <motion.div 
          className="mt-8 p-6 rounded-2xl bg-gradient-to-r from-slate-900 via-indigo-950 to-slate-900 text-white shadow-xl border border-indigo-800/50 flex flex-col sm:flex-row items-center justify-between gap-6"
          initial={{ opacity: 0, y: 20 }} 
          animate={{ opacity: 1, y: 0 }} 
          transition={{ duration: 0.6, delay: 0.6 }}
        >
          <div className="space-y-1 text-center sm:text-left">
            <div className="flex items-center justify-center sm:justify-start gap-2 text-cyan-400 font-semibold">
              <Sparkles className="w-5 h-5" />
              <span>FutureForge AI Assistant Hub</span>
            </div>
            <p className="text-sm text-slate-300 max-w-xl">
              Need guidance on how our neural engine works or want to share ideas? Explore our AI creation guide or send feedback directly to our engineering team.
            </p>
          </div>

          <div className="flex flex-wrap items-center justify-center gap-3 shrink-0">
            {/* Help Assist Modal Sheet */}
            <Sheet>
              <SheetTrigger asChild>
                <Button variant="outline" className="bg-white/10 hover:bg-white/20 border-white/20 text-white gap-2 font-medium">
                  <HelpCircle className="w-4 h-4 text-cyan-400" />
                  Help & AI Guide
                </Button>
              </SheetTrigger>
              <SheetContent side="right" className="w-[400px] sm:w-[540px] border-slate-200 dark:border-slate-800 flex flex-col overflow-y-auto">
                <SheetHeader>
                  <SheetTitle className="text-2xl font-bold flex items-center gap-2">
                    <Sparkles className="w-6 h-6 text-cyan-500" />
                    How FutureForge AI Works
                  </SheetTitle>
                  <SheetDescription>
                    Understand how our AI engine creates your personalized career architecture.
                  </SheetDescription>
                </SheetHeader>

                <div className="space-y-6 py-6 text-slate-700 dark:text-slate-300 flex-1">
                  <div className="p-4 rounded-xl bg-cyan-50 dark:bg-cyan-950/30 border border-cyan-200 dark:border-cyan-800 space-y-2">
                    <h4 className="font-semibold text-cyan-900 dark:text-cyan-200 flex items-center gap-2">
                      <Cpu className="w-4 h-4 text-cyan-600" />
                      Powered by GPT OSS 120B (Groq Cloud)
                    </h4>
                    <p className="text-sm text-cyan-800 dark:text-cyan-300 leading-relaxed">
                      Our backend leverages high-speed neural processing to analyze market trends, skill gaps, and role requirements in real time.
                    </p>
                  </div>

                  <div className="space-y-4">
                    <h4 className="font-semibold text-slate-900 dark:text-white flex items-center gap-2">
                      <Lightbulb className="w-5 h-5 text-amber-500" />
                      How Everything is Created
                    </h4>

                    <div className="space-y-3">
                      <div className="flex gap-3 items-start">
                        <div className="w-6 h-6 rounded-full bg-blue-100 text-blue-600 flex items-center justify-center text-xs font-bold shrink-0 mt-0.5">1</div>
                        <div>
                          <p className="font-medium text-sm text-slate-900 dark:text-slate-100">Complete Your Profile</p>
                          <p className="text-xs text-slate-500">Add your existing skills, education, and target career goal. This acts as the blueprint for the AI.</p>
                        </div>
                      </div>

                      <div className="flex gap-3 items-start">
                        <div className="w-6 h-6 rounded-full bg-blue-100 text-blue-600 flex items-center justify-center text-xs font-bold shrink-0 mt-0.5">2</div>
                        <div>
                          <p className="font-medium text-sm text-slate-900 dark:text-slate-100">Generate Career Roadmaps</p>
                          <p className="text-xs text-slate-500">Go to Roadmaps and click Generate. The AI crafts step-by-step milestones, recommended certifications, and timeline estimates.</p>
                        </div>
                      </div>

                      <div className="flex gap-3 items-start">
                        <div className="w-6 h-6 rounded-full bg-blue-100 text-blue-600 flex items-center justify-center text-xs font-bold shrink-0 mt-0.5">3</div>
                        <div>
                          <p className="font-medium text-sm text-slate-900 dark:text-slate-100">FutureForge AI Mentorship</p>
                          <p className="text-xs text-slate-500">Use the interactive chat to ask interview questions, salary advice, or request code reviews from your 24/7 FutureForge AI Mentor.</p>
                        </div>
                      </div>
                    </div>
                  </div>

                  <div className="p-4 rounded-xl bg-slate-100 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 space-y-2">
                    <h4 className="font-semibold text-slate-900 dark:text-white text-sm">💡 Pro Tip for Best Results</h4>
                    <p className="text-xs text-slate-600 dark:text-slate-400">
                      Keep your resume skills updated! The more detailed your profile is, the more accurate and tailored your AI recommendations and roadmaps will be.
                    </p>
                  </div>
                </div>
              </SheetContent>
            </Sheet>

            {/* Give Feedback Trigger Button */}
            <FeedbackModule trigger={
              <Button className="bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-semibold gap-2 shadow-lg shadow-cyan-500/20">
                <MessageSquarePlus className="w-4 h-4" />
                Give Feedback
              </Button>
            } />
          </div>
        </motion.div>
      </div>
    </div>
  )
}

export default Dashboard
