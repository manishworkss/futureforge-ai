# FutureForge AI — Frontend

React 19 + TypeScript + Vite SPA for the **FutureForge AI** Student Workspace, **FutureForge AI Mentor**, isolated **Recruiter Portal**, and public certificate verifier.

## Stack

- **React 19** + **TypeScript 6** + **Vite 8** (port `3000`, vendor chunk splitting)
- **Tailwind CSS 3.4** + `@tailwindcss/typography`
- **Base UI (`@base-ui/react`)**, **Framer Motion**, **Lucide React**, **React Markdown**
- **Axios** (single-flight refresh interceptors; isolated `recruiterAccessToken` client)
- **Vitest** + **React Testing Library**

## Local Setup

```bash
cd futureforge-ui
cp .env.example .env   # sets VITE_API_URL=http://localhost:8080
npm install
npm run dev
```

App runs at `http://localhost:3000`.

## Scripts

- `npm run dev` — Start Vite development server (`:3000`)
- `npm run test` — Run Vitest unit/component test suite
- `npm run lint` — Run ESLint (`0` errors, `0` warnings)
- `npx tsc -b` — Run TypeScript project-references type-check
- `npm run build` — Build production bundle to `dist/`

## Structure

```text
src/
├── components/
│   ├── layout/     # Navbar, Sidebar, Footer, AppLayout
│   ├── shared/     # FeedbackModule, JourneyStatusBadge, ProfileLockGate, QrCodeSvg
│   └── ui/         # Reusable UI primitives
├── lib/            # api.ts, recruiterApi.ts, journeyApi.ts, profileCalibration.ts, utils.ts
└── pages/
    ├── Landing.tsx, PortalLanding.tsx, Dashboard.tsx, PublicCertificateVerifyPage.tsx
    ├── analysis/   # CareerAnalysis.tsx
    ├── auth/       # Login, Register, ForgotPassword, OtpVerification, OAuth2RedirectHandler
    ├── chat/       # Chat.tsx (FutureForge AI Mentor)
    ├── domains/    # DomainRecommendation.tsx
    ├── journey/    # 8 gated Student Learning Journey pages
    ├── profile/    # Profile.tsx (Student Profile + PDF Resume auto-fill)
    ├── recruiter/  # RecruiterPortal.tsx (isolated HR workspace)
    └── roadmap/    # Roadmap.tsx & Assessment.tsx
```
