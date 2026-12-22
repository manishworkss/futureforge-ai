import { useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Menu, GraduationCap, Briefcase } from 'lucide-react'
import { Sheet, SheetContent, SheetHeader, SheetTitle, SheetTrigger } from '@/components/ui/sheet'

export const Navbar = () => {
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();

  const getHref = (hash: string) => {
    return location.pathname === '/' ? hash : `/${hash}`;
  };

  const navLinks = [
    { label: 'Features', hash: '#features' },
    { label: 'How it works', hash: '#how-it-works' },
    { label: 'Testimonials', hash: '#testimonials' },
    { label: 'FAQ', hash: '#faq' },
  ];

  const isRecruiterPage = location.pathname.startsWith('/recruiter-portal');
  const isStudentPage = location.pathname.startsWith('/student-workspace');

  return (
    <nav className="sticky top-0 z-50 w-full border-b border-slate-200 bg-white/95 backdrop-blur-md">
      <div className="max-w-6xl mx-auto flex h-20 sm:h-24 items-center justify-between px-4 sm:px-8 gap-4">
        
        {/* Brand */}
        <div className="flex items-center shrink-0">
          <Link to="/" className="flex items-center group py-1">
            <img 
              src="/logo-brand.png?v=2" 
              alt="FutureForge AI" 
              className="h-14 sm:h-16 md:h-18 lg:h-20 w-auto object-contain transition-transform duration-200 group-hover:scale-[1.02]" 
            />
          </Link>
        </div>
        
        {/* Desktop Links */}
        <div className="hidden lg:flex items-center space-x-7 text-sm font-medium text-slate-600">
          {navLinks.map((link) => (
            <a 
              key={link.hash} 
              href={getHref(link.hash)} 
              className="hover:text-cyan-600 transition-colors"
            >
              {link.label}
            </a>
          ))}
        </div>

        {/* Desktop Portal Module Buttons (Direct Page Navigation) */}
        <div className="flex items-center gap-2.5 shrink-0">
          <div className="hidden md:flex items-center gap-2.5">
            <Link to="/recruiter-portal">
              <Button
                variant="outline"
                className={isRecruiterPage ? 'border-cyan-500 text-cyan-700 bg-cyan-50' : ''}
              >
                <Briefcase className="h-4 w-4" />
                <span>Recruiter Portal</span>
              </Button>
            </Link>

            <Link to="/student-workspace">
              <Button className={isStudentPage ? 'bg-cyan-700' : ''}>
                <GraduationCap className="h-4 w-4" />
                <span>Student Workspace</span>
              </Button>
            </Link>
          </div>

          {/* Mobile Navigation Sheet */}
          <div className="md:hidden">
            <Sheet open={mobileOpen} onOpenChange={setMobileOpen}>
              <SheetTrigger asChild>
                <Button variant="ghost" size="icon" className="text-slate-700 hover:bg-slate-100 h-9 w-9">
                  <Menu className="h-5 w-5" />
                  <span className="sr-only">Toggle navigation menu</span>
                </Button>
              </SheetTrigger>
              <SheetContent side="right" className="w-[300px] sm:w-[360px] p-6 bg-white border-slate-200">
                <SheetHeader className="text-left border-b border-slate-100 pb-4">
                  <SheetTitle className="flex items-center text-lg font-bold">
                    <img src="/logo-brand.png?v=2" alt="FutureForge AI" className="h-12 w-auto object-contain" />
                  </SheetTitle>
                </SheetHeader>

                <div className="flex flex-col space-y-3 py-5">
                  {navLinks.map((link) => (
                    <a
                      key={link.hash}
                      href={getHref(link.hash)}
                      onClick={() => setMobileOpen(false)}
                      className="text-sm font-medium text-slate-700 hover:text-cyan-600 transition-colors py-1.5 border-b border-slate-50"
                    >
                      {link.label}
                    </a>
                  ))}

                  {/* Mobile Student Workspace Box */}
                  <div className="mt-3 rounded-xl border border-cyan-200 bg-cyan-50/50 p-3.5 space-y-2.5">
                    <p className="text-xs font-bold uppercase tracking-wider text-cyan-800 flex items-center gap-1.5">
                      <GraduationCap className="h-4 w-4" /> Student Workspace
                    </p>
                    <div className="grid grid-cols-2 gap-2">
                      <Link to="/auth/login?portal=student" onClick={() => setMobileOpen(false)}>
                        <Button variant="outline" size="sm" className="w-full justify-center">
                          Sign In
                        </Button>
                      </Link>
                      <Link to="/auth/register?portal=student" onClick={() => setMobileOpen(false)}>
                        <Button size="sm" className="w-full justify-center">
                          Sign Up
                        </Button>
                      </Link>
                    </div>
                  </div>

                  {/* Mobile Recruiter Portal Box */}
                  <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5 space-y-2.5">
                    <p className="text-xs font-bold uppercase tracking-wider text-slate-700 flex items-center gap-1.5">
                      <Briefcase className="h-4 w-4" /> Recruiter Portal
                    </p>
                    <div className="grid grid-cols-2 gap-2">
                      <Link to="/auth/login?portal=recruiter" onClick={() => setMobileOpen(false)}>
                        <Button variant="outline" size="sm" className="w-full justify-center">
                          Sign In
                        </Button>
                      </Link>
                      <Link to="/auth/register?portal=recruiter" onClick={() => setMobileOpen(false)}>
                        <Button size="sm" className="w-full justify-center">
                          Sign Up
                        </Button>
                      </Link>
                    </div>
                  </div>
                </div>
              </SheetContent>
            </Sheet>
          </div>
        </div>

      </div>
    </nav>
  )
}

export default Navbar;
