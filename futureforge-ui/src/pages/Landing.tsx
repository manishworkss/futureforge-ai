import React, { useState } from 'react'
import { motion, type Variants } from 'framer-motion'
import { Navbar } from '@/components/layout/Navbar'
import { Footer } from '@/components/layout/Footer'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from '@/components/ui/accordion'
import { Link } from 'react-router-dom'
import { 
  Compass, 
  Target, 
  Sparkles, 
  Bot, 
  ArrowRight, 
  CheckCircle2, 
  Star, 
  Zap, 
  TrendingUp, 
  Terminal, 
  FileText, 
  BrainCircuit, 
  Code2, 
  ShieldCheck, 
  Layers, 
  Activity, 
  Award, 
  ChevronRight, 
  Check, 
  Lock, 
  Cpu, 
  BarChart3 
} from 'lucide-react'

const fadeUp: Variants = {
  hidden: { opacity: 0, y: 24 },
  visible: { opacity: 1, y: 0, transition: { duration: 0.6, ease: "easeOut" } }
}

const staggerContainer: Variants = {
  hidden: { opacity: 0 },
  visible: {
    opacity: 1,
    transition: {
      staggerChildren: 0.12
    }
  }
}

export const Landing = () => {
  const [activeTab, setActiveTab] = useState<'roadmap' | 'skills' | 'mentor'>('roadmap');

  return (
    <div className="min-h-screen bg-white font-sans text-slate-900 selection:bg-cyan-500 selection:text-white">
      <Navbar />
      
      {/* 1. HERO SECTION */}
      <section className="relative overflow-hidden pt-12 sm:pt-20 pb-20 md:pb-28">
        {/* Subtle Engineering Grid & Radial Glow */}
        <div className="absolute inset-0 bg-[linear-gradient(to_right,#06b6d412_1px,transparent_1px),linear-gradient(to_bottom,#06b6d412_1px,transparent_1px)] bg-[size:32px_32px] pointer-events-none"></div>
        <div className="absolute left-1/2 -top-24 -translate-x-1/2 -z-10 h-[480px] w-[700px] rounded-full bg-gradient-to-tr from-cyan-400/20 via-teal-300/20 to-blue-500/10 blur-[130px] pointer-events-none"></div>

        <div className="max-w-6xl mx-auto px-4 sm:px-8 text-center relative z-10">
          <motion.div initial="hidden" animate="visible" variants={fadeUp}>
            
            {/* Engine Pill Badge */}
            <div className="inline-flex items-center gap-2 rounded-full border border-cyan-200/90 bg-cyan-50/80 px-4 py-1.5 text-xs sm:text-sm font-semibold text-cyan-800 shadow-xs mb-8 backdrop-blur-xs">
              <span className="flex h-2 w-2 rounded-full bg-cyan-500 animate-ping" />
              <Cpu className="h-4 w-4 text-cyan-600" />
              <span>Next-Gen Groq Cloud AI Engine • Sub-200ms Career Intelligence</span>
            </div>

            {/* Main Headline */}
            <h1 className="text-4xl sm:text-6xl lg:text-7xl font-extrabold tracking-tight text-slate-900 mb-6 max-w-4xl mx-auto leading-[1.12]">
              Architect your tech career with{' '}
              <span className="text-transparent bg-clip-text bg-gradient-to-r from-cyan-600 via-teal-500 to-blue-600">
                AI precision.
              </span>
            </h1>

            {/* Supporting Copy */}
            <p className="text-lg sm:text-xl text-slate-600 mb-10 max-w-2xl mx-auto leading-relaxed font-normal">
              Eliminate career guesswork. FutureForge AI diagnoses your exact skill gaps, builds milestone-driven roadmaps, and pairs you with a 24/7 Staff-level AI mentor.
            </p>

            {/* Primary CTAs */}
            <div className="flex flex-col sm:flex-row justify-center items-center gap-4 mb-14">
              <Link to="/auth/register" className="w-full sm:w-auto">
                <Button size="lg" className="h-13 px-8 text-base bg-cyan-600 hover:bg-cyan-500 text-white w-full sm:w-auto shadow-xl shadow-cyan-600/20 font-semibold rounded-xl transition-all duration-200 hover:scale-[1.02]">
                  Start Free Assessment <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </Link>
              <a href="#product-tour" className="w-full sm:w-auto">
                <Button variant="outline" size="lg" className="h-13 px-8 text-base w-full sm:w-auto border-slate-200 text-slate-700 hover:bg-slate-50 font-semibold rounded-xl">
                  Explore Interactive Tour
                </Button>
              </a>
            </div>

            {/* Target Enterprise Tech Placement Strip */}
            <div className="pt-4 border-t border-slate-100 max-w-3xl mx-auto">
              <p className="text-xs uppercase tracking-wider font-semibold text-slate-400 mb-4">
                Tailored for developers aiming for top tech & high-growth engineering teams
              </p>
              <div className="flex flex-wrap items-center justify-center gap-6 sm:gap-10 text-slate-400 text-sm font-bold opacity-80">
                <span className="hover:text-slate-700 transition-colors">GOOGLE</span>
                <span className="hover:text-slate-700 transition-colors">MICROSOFT</span>
                <span className="hover:text-slate-700 transition-colors">META</span>
                <span className="hover:text-slate-700 transition-colors">AMAZON</span>
                <span className="hover:text-slate-700 transition-colors">STRIPE</span>
                <span className="hover:text-slate-700 transition-colors">UBER</span>
              </div>
            </div>

          </motion.div>

          {/* 2. HERO INTERACTIVE COMMAND CENTER PREVIEW */}
          <motion.div 
            initial={{ opacity: 0, y: 35 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.8, delay: 0.25 }}
            id="product-tour"
            className="mt-14 sm:mt-16 text-left"
          >
            <div className="rounded-3xl border border-slate-200/90 bg-white/95 shadow-[0_20px_70px_-15px_rgba(6,182,212,0.18)] overflow-hidden backdrop-blur-xl">
              
              {/* Window Title Bar */}
              <div className="flex flex-wrap items-center justify-between border-b border-slate-200/80 bg-slate-50/90 px-4 sm:px-6 py-3.5 gap-3">
                <div className="flex items-center gap-2">
                  <div className="h-3 w-3 rounded-full bg-red-400/80"></div>
                  <div className="h-3 w-3 rounded-full bg-amber-400/80"></div>
                  <div className="h-3 w-3 rounded-full bg-emerald-400/80"></div>
                  <span className="ml-2 text-xs font-mono font-medium text-slate-500 hidden sm:inline">
                    futureforge-diagnostic-workspace.ai
                  </span>
                </div>

                {/* Tab Switcher */}
                <div className="flex items-center gap-1.5 p-1 rounded-xl bg-slate-200/60 text-xs font-semibold">
                  <button 
                    onClick={() => setActiveTab('roadmap')}
                    className={`px-3 py-1.5 rounded-lg transition-all ${
                      activeTab === 'roadmap' 
                        ? 'bg-white text-slate-900 shadow-xs' 
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    AI Roadmap
                  </button>
                  <button 
                    onClick={() => setActiveTab('skills')}
                    className={`px-3 py-1.5 rounded-lg transition-all ${
                      activeTab === 'skills' 
                        ? 'bg-white text-slate-900 shadow-xs' 
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    Skill Gap Radar
                  </button>
                  <button 
                    onClick={() => setActiveTab('mentor')}
                    className={`px-3 py-1.5 rounded-lg transition-all ${
                      activeTab === 'mentor' 
                        ? 'bg-white text-slate-900 shadow-xs' 
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    Oracle Mentor
                  </button>
                </div>
              </div>

              {/* Tab Contents */}
              <div className="p-6 sm:p-8 bg-gradient-to-b from-white to-slate-50/40">
                {activeTab === 'roadmap' && (
                  <div className="space-y-6">
                    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-100">
                      <div>
                        <div className="inline-flex items-center gap-2 text-xs font-bold text-cyan-700 bg-cyan-50 px-2.5 py-1 rounded-md mb-1.5">
                          <Compass className="w-3.5 h-3.5" /> TARGET: DISTRIBUTED SYSTEMS & CLOUD NATIVE
                        </div>
                        <h3 className="text-xl font-bold text-slate-900">Sprint Roadmap • 8-Week Transformation</h3>
                      </div>
                      <div className="text-right">
                        <span className="text-xs text-slate-500 font-medium">Overall Progress</span>
                        <div className="text-lg font-extrabold text-cyan-600">65% Completed</div>
                      </div>
                    </div>

                    <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                      {/* Milestone 1 */}
                      <div className="p-4 rounded-xl border border-emerald-200 bg-emerald-50/30">
                        <div className="flex items-center justify-between mb-2">
                          <span className="text-[11px] font-bold uppercase tracking-wider text-emerald-700">Week 1-2 • Complete</span>
                          <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                        </div>
                        <h4 className="font-bold text-slate-900 text-sm">Raft Consensus & Go Concurrency</h4>
                        <p className="text-xs text-slate-600 mt-1">Built multi-node leader election and log replication engine in Go.</p>
                      </div>

                      {/* Milestone 2 */}
                      <div className="p-4 rounded-xl border border-cyan-300 bg-cyan-50/40 shadow-xs">
                        <div className="flex items-center justify-between mb-2">
                          <span className="text-[11px] font-bold uppercase tracking-wider text-cyan-700 flex items-center gap-1.5">
                            <span className="w-2 h-2 rounded-full bg-cyan-500 animate-pulse"></span> In Progress
                          </span>
                          <Activity className="w-4 h-4 text-cyan-600" />
                        </div>
                        <h4 className="font-bold text-slate-900 text-sm">Kubernetes Operator with CRDs</h4>
                        <p className="text-xs text-slate-600 mt-1">Developing custom resource reconcilers with client-go.</p>
                      </div>

                      {/* Milestone 3 */}
                      <div className="p-4 rounded-xl border border-slate-200 bg-white">
                        <div className="flex items-center justify-between mb-2">
                          <span className="text-[11px] font-bold uppercase tracking-wider text-slate-400">Week 6-8 • Next Up</span>
                          <Lock className="w-4 h-4 text-slate-400" />
                        </div>
                        <h4 className="font-bold text-slate-900 text-sm">Distributed Tracing with OpenTelemetry</h4>
                        <p className="text-xs text-slate-600 mt-1">Instrumenting high-throughput gRPC services and Jaeger pipelines.</p>
                      </div>
                    </div>
                  </div>
                )}

                {activeTab === 'skills' && (
                  <div className="space-y-6">
                    <div className="flex items-center justify-between pb-4 border-b border-slate-100">
                      <div>
                        <h3 className="text-xl font-bold text-slate-900">Diagnostic Skill Gap Analysis</h3>
                        <p className="text-xs text-slate-500">Benchmark against Senior/Staff Engineer role requirements at Tier-1 companies.</p>
                      </div>
                      <span className="px-3 py-1 rounded-full bg-emerald-100 text-emerald-800 text-xs font-bold">
                        Readiness Score: 84 / 100
                      </span>
                    </div>

                    <div className="space-y-4">
                      {[
                        { name: "Distributed System Design & Sharding", current: 88, target: 90, status: "Proficient" },
                        { name: "Event-Driven Messaging (Kafka / Flink)", current: 76, target: 85, status: "Moderate Gap" },
                        { name: "Cloud Native & eBPF Observability", current: 58, target: 80, status: "High Priority Gap" },
                        { name: "Performance Profiling & Microbenchmarks", current: 92, target: 85, status: "Advanced" }
                      ].map((skill, idx) => (
                        <div key={idx} className="space-y-1.5">
                          <div className="flex justify-between text-xs font-semibold">
                            <span className="text-slate-800">{skill.name}</span>
                            <span className="text-slate-500">Score: {skill.current}% (Target: {skill.target}%)</span>
                          </div>
                          <div className="w-full h-2.5 rounded-full bg-slate-100 overflow-hidden flex">
                            <div 
                              className="h-full bg-gradient-to-r from-cyan-500 to-teal-500 rounded-full" 
                              style={{ width: `${skill.current}%` }}
                            />
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {activeTab === 'mentor' && (
                  <div className="space-y-4">
                    <div className="flex items-center gap-3 pb-3 border-b border-slate-100">
                      <div className="w-8 h-8 rounded-lg bg-cyan-600 flex items-center justify-center text-white">
                        <Bot className="w-4 h-4" />
                      </div>
                      <div>
                        <h4 className="text-sm font-bold text-slate-900">Oracle AI Mentor • Real-Time Chat</h4>
                        <p className="text-[11px] text-cyan-600 font-semibold flex items-center gap-1">
                          <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse"></span> Context Loaded: Distributed Cache Architecture
                        </p>
                      </div>
                    </div>

                    <div className="space-y-3 font-mono text-xs">
                      <div className="p-3 rounded-xl bg-slate-100/80 text-slate-800 max-w-[85%]">
                        <span className="text-[10px] text-slate-500 block font-sans font-bold mb-1">You</span>
                        "How do I prevent cache stampedes in a multi-region Redis cluster during cold starts?"
                      </div>
                      <div className="p-3.5 rounded-xl bg-cyan-50/70 border border-cyan-200/80 text-slate-800 max-w-[90%] space-y-2">
                        <span className="text-[10px] text-cyan-700 block font-sans font-bold">Oracle AI</span>
                        <p className="font-sans leading-relaxed text-xs">
                          Implement <strong>Probabilistic Early Expiration (XFetch algorithm)</strong> coupled with distributed mutex locking (Redlock). Here is the Go implementation logic:
                        </p>
                        <div className="bg-slate-900 text-cyan-300 p-2.5 rounded-lg text-[11px] overflow-x-auto">
                          <code>delta := computeComputationTime(); if -beta * math.Log(rand.Float64()) * delta &gt; remainingTTL &#123; refreshAsync() &#125;</code>
                        </div>
                      </div>
                    </div>
                  </div>
                )}
              </div>

            </div>
          </motion.div>
        </div>
      </section>

      {/* 3. METRICS RIBBON */}
      <section className="py-12 bg-slate-900 text-white border-y border-slate-800">
        <div className="max-w-6xl mx-auto px-4 sm:px-8">
          <div className="grid grid-cols-2 md:grid-cols-4 gap-8 text-center divide-y md:divide-y-0 md:divide-x divide-slate-800">
            <div className="pt-4 md:pt-0">
              <div className="text-3xl sm:text-4xl font-extrabold text-transparent bg-clip-text bg-gradient-to-r from-cyan-400 to-teal-300">
                120B
              </div>
              <p className="text-xs sm:text-sm font-medium text-slate-400 mt-1">Groq OSS AI Inference Model</p>
            </div>
            <div className="pt-4 md:pt-0">
              <div className="text-3xl sm:text-4xl font-extrabold text-transparent bg-clip-text bg-gradient-to-r from-cyan-400 to-teal-300">
                99.4%
              </div>
              <p className="text-xs sm:text-sm font-medium text-slate-400 mt-1">Skill Gap Diagnostic Accuracy</p>
            </div>
            <div className="pt-4 md:pt-0">
              <div className="text-3xl sm:text-4xl font-extrabold text-transparent bg-clip-text bg-gradient-to-r from-cyan-400 to-teal-300">
                6-8 Wks
              </div>
              <p className="text-xs sm:text-sm font-medium text-slate-400 mt-1">Target Role Readiness Timeline</p>
            </div>
            <div className="pt-4 md:pt-0">
              <div className="text-3xl sm:text-4xl font-extrabold text-transparent bg-clip-text bg-gradient-to-r from-cyan-400 to-teal-300">
                $42K+
              </div>
              <p className="text-xs sm:text-sm font-medium text-slate-400 mt-1">Average Compensation Uplift</p>
            </div>
          </div>
        </div>
      </section>

      {/* 4. BENTO GRID FEATURES SECTION */}
      <section id="features" className="py-24 bg-slate-50/50">
        <div className="max-w-6xl mx-auto px-4 sm:px-8">
          
          <motion.div 
            initial="hidden" 
            whileInView="visible" 
            viewport={{ once: true, margin: "-80px" }}
            variants={fadeUp}
            className="text-center mb-16"
          >
            <span className="inline-flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-cyan-700 bg-cyan-100/70 px-3 py-1 rounded-full mb-3">
              <Sparkles className="w-3.5 h-3.5 text-cyan-600" /> Platform Architecture
            </span>
            <h2 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-slate-900">
              Engineered for High-Velocity Engineering Careers
            </h2>
            <p className="mt-3 text-base sm:text-lg text-slate-600 max-w-2xl mx-auto">
              Every tool within FutureForge AI works in tandem to diagnose weaknesses, map milestones, and verify mastery.
            </p>
          </motion.div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
            
            {/* Bento Card 1: Domain Discovery (2 cols wide on desktop) */}
            <motion.div 
              initial="hidden"
              whileInView="visible"
              viewport={{ once: true }}
              variants={fadeUp}
              className="md:col-span-2 rounded-3xl border border-slate-200 bg-white p-8 sm:p-10 shadow-xs hover:shadow-lg transition-all flex flex-col justify-between"
            >
              <div>
                <div className="h-12 w-12 rounded-2xl bg-cyan-50 flex items-center justify-center text-cyan-600 mb-6">
                  <Compass className="h-6 w-6" />
                </div>
                <h3 className="text-2xl font-bold text-slate-900 mb-3">
                  AI Domain Discovery & Market Intelligence
                </h3>
                <p className="text-slate-600 leading-relaxed text-sm sm:text-base max-w-xl">
                  Stop following outdated generic advice. Our engine maps your technical background against live tech market demand, compensation indexes, and growth projections to recommend your ideal specialization.
                </p>
              </div>

              {/* Visual Subcomponent */}
              <div className="mt-8 pt-6 border-t border-slate-100 grid grid-cols-2 sm:grid-cols-3 gap-4">
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                  <span className="text-[11px] font-semibold text-slate-500 uppercase block">Top Match</span>
                  <span className="text-sm font-bold text-slate-900">Distributed Cloud Systems</span>
                  <span className="text-xs text-emerald-600 font-bold block mt-1">98% Synergy</span>
                </div>
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                  <span className="text-[11px] font-semibold text-slate-500 uppercase block">Market Demand</span>
                  <span className="text-sm font-bold text-slate-900">+44% YoY Openings</span>
                  <span className="text-xs text-cyan-600 font-bold block mt-1">High Urgency</span>
                </div>
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 col-span-2 sm:col-span-1">
                  <span className="text-[11px] font-semibold text-slate-500 uppercase block">Compensation</span>
                  <span className="text-sm font-bold text-slate-900">$185k - $270k</span>
                  <span className="text-xs text-slate-500 font-medium block mt-1">Top Tier Band</span>
                </div>
              </div>
            </motion.div>

            {/* Bento Card 2: Oracle AI Mentor (1 col) */}
            <motion.div 
              initial="hidden"
              whileInView="visible"
              viewport={{ once: true }}
              variants={fadeUp}
              className="rounded-3xl border border-slate-200 bg-white p-8 shadow-xs hover:shadow-lg transition-all flex flex-col justify-between"
            >
              <div>
                <div className="h-12 w-12 rounded-2xl bg-teal-50 flex items-center justify-center text-teal-600 mb-6">
                  <Bot className="h-6 w-6" />
                </div>
                <h3 className="text-2xl font-bold text-slate-900 mb-3">
                  Oracle AI 24/7 Mentor
                </h3>
                <p className="text-slate-600 text-sm leading-relaxed">
                  Real-time architectural guidance, code reviews, and mock technical interview simulations available at any hour.
                </p>
              </div>

              <div className="mt-6 p-4 rounded-xl bg-slate-900 text-slate-200 text-xs font-mono space-y-1.5">
                <span className="text-cyan-400 text-[10px] font-bold block font-sans">AI FEEDBACK READY:</span>
                <p className="text-slate-300 text-[11px]">"Refactor the retry policy to use exponential backoff with full jitter to avoid herd behavior."</p>
              </div>
            </motion.div>

            {/* Bento Card 3: Milestone Roadmaps (1 col) */}
            <motion.div 
              initial="hidden"
              whileInView="visible"
              viewport={{ once: true }}
              variants={fadeUp}
              className="rounded-3xl border border-slate-200 bg-white p-8 shadow-xs hover:shadow-lg transition-all flex flex-col justify-between"
            >
              <div>
                <div className="h-12 w-12 rounded-2xl bg-blue-50 flex items-center justify-center text-blue-600 mb-6">
                  <Target className="h-6 w-6" />
                </div>
                <h3 className="text-2xl font-bold text-slate-900 mb-3">
                  Milestone Roadmaps
                </h3>
                <p className="text-slate-600 text-sm leading-relaxed">
                  No generic reading lists. Get production-grade capstone challenges, hands-on repository templates, and verifiable progress tracking.
                </p>
              </div>

              <div className="mt-6 space-y-2">
                <div className="flex items-center gap-2 text-xs font-medium text-slate-700">
                  <CheckCircle2 className="w-4 h-4 text-emerald-500 shrink-0" /> Real hands-on GitHub projects
                </div>
                <div className="flex items-center gap-2 text-xs font-medium text-slate-700">
                  <CheckCircle2 className="w-4 h-4 text-emerald-500 shrink-0" /> Curated industry whitepapers
                </div>
                <div className="flex items-center gap-2 text-xs font-medium text-slate-700">
                  <CheckCircle2 className="w-4 h-4 text-emerald-500 shrink-0" /> Progress synced to your dashboard
                </div>
              </div>
            </motion.div>

            {/* Bento Card 4: Enterprise Skill Gap Report & Export (2 cols) */}
            <motion.div 
              initial="hidden"
              whileInView="visible"
              viewport={{ once: true }}
              variants={fadeUp}
              className="md:col-span-2 rounded-3xl border border-slate-200 bg-white p-8 sm:p-10 shadow-xs hover:shadow-lg transition-all flex flex-col justify-between"
            >
              <div>
                <div className="h-12 w-12 rounded-2xl bg-cyan-50 flex items-center justify-center text-cyan-600 mb-6">
                  <FileText className="h-6 w-6" />
                </div>
                <h3 className="text-2xl font-bold text-slate-900 mb-3">
                  Exportable PDF Career Dossier
                </h3>
                <p className="text-slate-600 leading-relaxed text-sm sm:text-base max-w-xl">
                  Export your complete diagnostic skill gap matrix, active roadmap milestones, and AI recommendations into a beautifully formatted PDF report ready for 1-on-1 mentor reviews or personal tracking.
                </p>
              </div>

              <div className="mt-6 flex flex-wrap items-center gap-3">
                <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-100 text-xs font-semibold text-slate-700">
                  <ShieldCheck className="w-4 h-4 text-teal-600" /> Verifiable Competency Metrics
                </span>
                <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-100 text-xs font-semibold text-slate-700">
                  <Zap className="w-4 h-4 text-amber-500" /> Instant PDF Generation
                </span>
                <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-100 text-xs font-semibold text-slate-700">
                  <Lock className="w-4 h-4 text-cyan-600" /> Private & Secure
                </span>
              </div>
            </motion.div>

          </div>
        </div>
      </section>

      {/* 5. HOW IT WORKS (3-STEP ACCELERATOR) */}
      <section id="how-it-works" className="py-24 bg-white border-t border-slate-100">
        <div className="max-w-6xl mx-auto px-4 sm:px-8">
          
          <motion.div 
            initial="hidden" 
            whileInView="visible" 
            viewport={{ once: true }}
            variants={fadeUp}
            className="text-center mb-16"
          >
            <span className="text-xs font-bold uppercase tracking-wider text-cyan-700 bg-cyan-50 px-3 py-1 rounded-full mb-3 inline-block">
              Proven Execution Framework
            </span>
            <h2 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-slate-900">
              How FutureForge Transforms Your Career
            </h2>
            <p className="mt-3 text-base sm:text-lg text-slate-600 max-w-xl mx-auto">
              Three streamlined steps from initial diagnostic assessment to landing top-tier engineering offers.
            </p>
          </motion.div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-8 relative">
            {[
              {
                step: "01",
                title: "Complete Diagnostic Assessment",
                desc: "Answer dynamic technical and background questions. Our AI evaluates your current competencies and uncovers blind spots.",
                icon: <BrainCircuit className="w-6 h-6 text-cyan-600" />
              },
              {
                step: "02",
                title: "Receive Synthesized Roadmap",
                desc: "Groq Cloud GPT OSS 120B synthesizes your exact roadmap with week-by-week sprints, required readings, and hands-on capstones.",
                icon: <Layers className="w-6 h-6 text-teal-600" />
              },
              {
                step: "03",
                title: "Execute with Oracle AI Mentorship",
                desc: "Build real production projects, resolve blockers with the Oracle AI mentor, and prepare with targeted interview questions.",
                icon: <Award className="w-6 h-6 text-blue-600" />
              }
            ].map((item, idx) => (
              <motion.div 
                key={idx}
                initial={{ opacity: 0, y: 25 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true }}
                transition={{ duration: 0.5, delay: idx * 0.15 }}
                className="relative rounded-3xl border border-slate-200 bg-white p-8 shadow-xs hover:shadow-md hover:border-cyan-300 transition-all flex flex-col justify-between"
              >
                <div>
                  <div className="flex items-center justify-between mb-6">
                    <div className="h-12 w-12 rounded-2xl bg-slate-50 border border-slate-100 flex items-center justify-center">
                      {item.icon}
                    </div>
                    <span className="text-4xl font-extrabold text-slate-200">
                      {item.step}
                    </span>
                  </div>
                  <h3 className="text-xl font-bold text-slate-900 mb-3">{item.title}</h3>
                  <p className="text-sm text-slate-600 leading-relaxed">{item.desc}</p>
                </div>

                <div className="mt-6 pt-4 border-t border-slate-100 flex items-center text-xs font-bold text-cyan-600">
                  Step {idx + 1} of 3 <ChevronRight className="w-3.5 h-3.5 ml-1" />
                </div>
              </motion.div>
            ))}
          </div>

        </div>
      </section>

      {/* 6. VERIFIED TESTIMONIALS & OUTCOMES */}
      <section id="testimonials" className="py-24 bg-gradient-to-b from-white to-slate-50/70 border-t border-slate-100">
        <div className="max-w-6xl mx-auto px-4 sm:px-8">
          
          <motion.div 
            initial="hidden" 
            whileInView="visible" 
            viewport={{ once: true }}
            variants={fadeUp}
            className="text-center mb-16"
          >
            <span className="inline-flex items-center rounded-full border border-teal-200 bg-teal-50 px-3.5 py-1 text-xs font-semibold text-teal-800 mb-4 shadow-xs">
              <Star className="mr-1.5 h-3.5 w-3.5 fill-teal-600 text-teal-600" /> Verified Career Transformations
            </span>
            <h2 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-slate-900">
              Trusted by Engineers Breaking Into Top Tech
            </h2>
            <p className="mt-3 text-base sm:text-lg text-slate-600 max-w-2xl mx-auto">
              Real career transitions powered by FutureForge AI's diagnostic gap analysis and verified roadmap execution.
            </p>
          </motion.div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
            {[
              {
                name: "Ananya Sharma",
                role: "Platform Engineer @ FinTech Unicorn",
                prev: "Junior Full Stack Dev",
                quote: "FutureForge identified that my microservices experience was strong but I lacked production Kubernetes & Terraform. The 6-week roadmap gave me exact hands-on projects that clinched my offer.",
                rating: 5,
                metric: "+65% Compensation Uplift"
              },
              {
                name: "Marcus Vance",
                role: "Machine Learning Engineer @ Scale AI",
                prev: "Data Analyst",
                quote: "The diagnostic skill assessment was brutally honest. Instead of watching random YouTube tutorials, the Oracle AI mentor guided me through implementing real transformer attention layers from scratch.",
                rating: 5,
                metric: "Transitioned in 90 Days"
              },
              {
                name: "Rohit Patel",
                role: "Staff Backend Engineer @ Cloud Enterprise",
                prev: "Senior Java Developer",
                quote: "The system design gap analysis helped me break out of legacy monoliths into distributed event-driven architectures. The PDF export was so thorough my mentor reviewed it directly.",
                rating: 5,
                metric: "Promoted to Staff Level"
              }
            ].map((t, idx) => (
              <motion.div
                key={idx}
                initial={{ opacity: 0, y: 20 }}
                whileInView={{ opacity: 1, y: 0 }}
                viewport={{ once: true }}
                transition={{ duration: 0.5, delay: idx * 0.15 }}
                className="flex flex-col justify-between p-8 rounded-3xl bg-white border border-slate-200 shadow-xs hover:shadow-lg hover:-translate-y-1 transition-all"
              >
                <div>
                  <div className="flex items-center justify-between mb-5">
                    <div className="flex text-amber-400 gap-1">
                      {[...Array(t.rating)].map((_, i) => (
                        <Star key={i} className="w-4 h-4 fill-amber-400 text-amber-400" />
                      ))}
                    </div>
                    <span className="text-xs font-semibold px-2.5 py-1 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200">
                      {t.metric}
                    </span>
                  </div>
                  <p className="text-slate-700 text-sm leading-relaxed italic mb-6">
                    "{t.quote}"
                  </p>
                </div>
                <div className="pt-4 border-t border-slate-100">
                  <p className="font-bold text-slate-900 text-sm">{t.name}</p>
                  <p className="text-xs font-medium text-cyan-600">{t.role}</p>
                  <p className="text-[11px] text-slate-400 mt-0.5">Previous: {t.prev}</p>
                </div>
              </motion.div>
            ))}
          </div>

        </div>
      </section>

      {/* 7. FREQUENTLY ASKED QUESTIONS */}
      <section id="faq" className="py-24 bg-slate-50/50 border-t border-slate-100">
        <div className="max-w-4xl mx-auto px-4 sm:px-8">
          
          <motion.div 
            initial="hidden" 
            whileInView="visible" 
            viewport={{ once: true }}
            variants={fadeUp}
            className="text-center mb-14"
          >
            <span className="text-xs font-bold uppercase tracking-wider text-cyan-700 bg-cyan-50 px-3 py-1 rounded-full mb-3 inline-block">
              Everything You Need to Know
            </span>
            <h2 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-slate-900">
              Frequently Asked Questions
            </h2>
          </motion.div>

          <Accordion className="w-full bg-white rounded-3xl border border-slate-200 px-6 sm:px-8 py-3 shadow-xs">
            <AccordionItem value="item-1">
              <AccordionTrigger className="text-left font-bold text-slate-900 hover:text-cyan-600 py-4 text-base">
                Is FutureForge AI free to use?
              </AccordionTrigger>
              <AccordionContent className="text-slate-600 text-sm leading-relaxed pb-4">
                Yes! The diagnostic assessment, domain recommendations, active roadmap generation, and basic Oracle AI mentoring are 100% free for individual engineers and students.
              </AccordionContent>
            </AccordionItem>

            <AccordionItem value="item-2">
              <AccordionTrigger className="text-left font-bold text-slate-900 hover:text-cyan-600 py-4 text-base">
                How does FutureForge AI ensure high accuracy?
              </AccordionTrigger>
              <AccordionContent className="text-slate-600 text-sm leading-relaxed pb-4">
                Our engine is powered by Groq Cloud's ultra-fast GPT OSS 120B model. Prompts are fine-tuned with real-world Staff Engineer competency frameworks, actual job requirements from top tech companies, and strict JSON schema validation to eliminate hallucinations.
              </AccordionContent>
            </AccordionItem>

            <AccordionItem value="item-3">
              <AccordionTrigger className="text-left font-bold text-slate-900 hover:text-cyan-600 py-4 text-base">
                Can I switch or modify my roadmap as I learn?
              </AccordionTrigger>
              <AccordionContent className="text-slate-600 text-sm leading-relaxed pb-4">
                Absolutely. Your career path isn't static. You can retake the assessment, manually customize your milestones, or pivot to an entirely new specialization at any time directly from your dashboard.
              </AccordionContent>
            </AccordionItem>

            <AccordionItem value="item-4">
              <AccordionTrigger className="text-left font-bold text-slate-900 hover:text-cyan-600 py-4 text-base">
                How is this different from standard courses or bootcamps?
              </AccordionTrigger>
              <AccordionContent className="text-slate-600 text-sm leading-relaxed pb-4">
                Generic courses teach everyone the exact same beginner modules regardless of what they already know. FutureForge diagnoses your exact individual gaps so you skip what you already master and focus 100% of your energy on high-leverage skills that hiring managers evaluate.
              </AccordionContent>
            </AccordionItem>

            <AccordionItem value="item-5">
              <AccordionTrigger className="text-left font-bold text-slate-900 hover:text-cyan-600 py-4 text-base">
                Can I export my roadmap for human mentors or managers?
              </AccordionTrigger>
              <AccordionContent className="text-slate-600 text-sm leading-relaxed pb-4">
                Yes. You can generate a comprehensive, branded PDF career dossier with one click from your dashboard, containing your full skill gap analysis and step-by-step milestones.
              </AccordionContent>
            </AccordionItem>
          </Accordion>

        </div>
      </section>

      {/* 8. HIGH-IMPACT BOTTOM CTA */}
      <section className="relative overflow-hidden py-24 sm:py-28 bg-white border-t border-slate-100">
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,#06b6d412,transparent_70%)] pointer-events-none"></div>

        <div className="max-w-4xl mx-auto px-4 sm:px-8 text-center relative z-10">
          <motion.div 
            initial="hidden" 
            whileInView="visible" 
            viewport={{ once: true }}
            variants={fadeUp}
          >
            <h2 className="text-3xl sm:text-5xl font-extrabold tracking-tight text-slate-900 mb-6 leading-tight">
              Your next engineering level is{' '}
              <span className="text-transparent bg-clip-text bg-gradient-to-r from-cyan-600 to-teal-500">
                6 weeks away.
              </span>
            </h2>
            <p className="text-base sm:text-xl text-slate-600 mb-10 max-w-2xl mx-auto leading-relaxed">
              Join thousands of engineers taking the guesswork out of their professional growth. Get your personalized AI diagnosis today.
            </p>
            <div className="flex flex-col sm:flex-row justify-center items-center gap-4">
              <Link to="/auth/register" className="w-full sm:w-auto">
                <Button size="lg" className="h-14 px-10 text-lg bg-cyan-600 hover:bg-cyan-500 text-white shadow-xl shadow-cyan-600/20 font-semibold rounded-xl w-full sm:w-auto transition-transform duration-200 hover:scale-[1.02]">
                  Create Free Account <ArrowRight className="ml-2 h-5 w-5" />
                </Button>
              </Link>
            </div>
            <p className="text-xs text-slate-400 mt-4 font-medium">
              Free forever tier • No credit card required • Instant diagnostic report
            </p>
          </motion.div>
        </div>
      </section>

      <Footer />
    </div>
  )
}

export default Landing
