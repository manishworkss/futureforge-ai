# FutureForge AI — Frontend

React 19 + TypeScript + Vite SPA for the FutureForge AI Career Intelligence Platform.

## Stack

- **React 19** + **TypeScript 6**
- **Vite 8** (configured on port `3000`)
- **Tailwind CSS 3.4** + `@tailwindcss/typography`
- **Base UI (`@base-ui/react`)**, **Framer Motion**, **Lucide React**, **React Markdown**
- **Axios** with Bearer JWT interceptors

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
- `npx tsc -b` — Run TypeScript project references type-check
- `npm run lint` — Run ESLint
- `npm run build` — Build production bundle to `dist/`

## Structure

```text
src/
├── components/
│   ├── layout/     # Navbar, Sidebar, Footer, AppLayout
│   ├── shared/     # FeedbackModule
│   └── ui/         # Reusable UI primitives
├── lib/            # Axios client (VITE_API_URL) & class-name helpers
└── pages/
    ├── Landing.tsx
    ├── Dashboard.tsx
    ├── analysis/   # CareerAnalysis.tsx
    ├── auth/       # Login, Register, OtpVerification, OAuth2RedirectHandler
    ├── chat/       # Chat.tsx (Oracle AI Mentor)
    ├── domains/    # DomainRecommendation.tsx
    ├── profile/    # Profile.tsx (Neural Profile + PDF Resume upload)
    └── roadmap/    # Roadmap.tsx & Assessment.tsx
```
