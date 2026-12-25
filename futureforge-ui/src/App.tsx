import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import { Login } from './pages/auth/Login'
import { Register } from './pages/auth/Register'
import { OtpVerification } from './pages/auth/OtpVerification'
import { ForgotPassword } from './pages/auth/ForgotPassword'
import { OAuth2RedirectHandler } from './pages/auth/OAuth2RedirectHandler'

import { Landing } from './pages/Landing'
import { PortalLanding } from './pages/PortalLanding'
import { AppLayout } from './components/layout/AppLayout'
import { Dashboard } from './pages/Dashboard'
import { Profile } from './pages/profile/Profile'
import { DomainRecommendation } from './pages/domains/DomainRecommendation'
import { CareerAnalysis } from './pages/analysis/CareerAnalysis'
import { Roadmap } from './pages/roadmap/Roadmap'
import { Assessment } from './pages/roadmap/Assessment'
import { Chat } from './pages/chat/Chat'
import { RecruiterPortal } from './pages/recruiter/RecruiterPortal'
import { PublicCertificateVerifyPage } from './pages/PublicCertificateVerifyPage'
import { InitialAssessmentPage } from './pages/journey/InitialAssessmentPage'
import { DomainSelectionPage } from './pages/journey/DomainSelectionPage'
import { PersonalizedRoadmapPage } from './pages/journey/PersonalizedRoadmapPage'
import { LearningWorkspacePage } from './pages/journey/LearningWorkspacePage'
import { AssessmentHistoryPage } from './pages/journey/AssessmentHistoryPage'
import { FinalCertificationPage } from './pages/journey/FinalCertificationPage'
import { SkillReportPage } from './pages/journey/SkillReportPage'
import { CareerOpportunitiesPage } from './pages/journey/CareerOpportunitiesPage'
import { Toaster } from './components/ui/sonner'
import { RouteTransitionManager } from './components/shared/RouteTransitionManager'

function App() {
  return (
    <BrowserRouter>
      <RouteTransitionManager />
      <Routes>
        {/* Public Routes */}
        <Route path="/" element={<Landing />} />
        <Route path="/student-workspace" element={<PortalLanding portal="student" />} />
        <Route path="/recruiter-portal" element={<PortalLanding portal="recruiter" />} />
        <Route path="/verify/:certificateCode" element={<PublicCertificateVerifyPage />} />
        
        {/* Auth Routes */}
        <Route path="/auth/login" element={<Login />} />
        <Route path="/auth/register" element={<Register />} />
        <Route path="/auth/otp" element={<OtpVerification />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/oauth2/redirect" element={<OAuth2RedirectHandler />} />
        <Route path="/recruiter" element={<RecruiterPortal />} />
        
        {/* Protected Routes */}
        <Route element={<AppLayout />}>
          <Route path="/dashboard" element={<Dashboard />} />
          <Route path="/profile" element={<Profile />} />
          <Route path="/domains" element={<DomainRecommendation />} />
          <Route path="/analysis" element={<CareerAnalysis />} />
          <Route path="/roadmap" element={<Roadmap />} />
          <Route path="/roadmap/assessment" element={<Assessment />} />
          <Route path="/assessment" element={<Navigate to="/roadmap/assessment" replace />} />
          <Route path="/journey/initial-assessment" element={<InitialAssessmentPage />} />
          <Route path="/journey/domains" element={<DomainSelectionPage />} />
          <Route path="/journey/roadmap" element={<PersonalizedRoadmapPage />} />
          <Route path="/journey/learn" element={<LearningWorkspacePage />} />
          <Route path="/journey/assessments" element={<AssessmentHistoryPage />} />
          <Route path="/journey/final-certification" element={<FinalCertificationPage />} />
          <Route path="/journey/skill-report" element={<SkillReportPage />} />
          <Route path="/journey/opportunities" element={<CareerOpportunitiesPage />} />
          <Route path="/chat" element={<Chat />} />
        </Route>
        
        {/* Catch all */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
      <Toaster position="bottom-right" richColors />
    </BrowserRouter>
  )
}

export default App
