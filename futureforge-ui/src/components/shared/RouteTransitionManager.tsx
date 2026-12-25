import { useEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { AnimatePresence, motion } from 'framer-motion';

/**
 * Global route navigation manager for FutureForge AI:
 * 1. Forces manual browser scroll restoration so old scroll offsets never stick.
 * 2. Resets scroll immediately to the top on every route change (or smoothly
 *    scrolls to an in-page `#hash` target below the sticky header).
 * 3. Displays a sleek top progress indicator bar on every SPA navigation so
 *    link clicks provide immediate visual loading feedback.
 */
export const RouteTransitionManager = () => {
  const location = useLocation();
  const [barKey, setBarKey] = useState(0);
  const [barVisible, setBarVisible] = useState(false);
  const isInitialMountRef = useRef(true);

  useEffect(() => {
    if ('scrollRestoration' in window.history) {
      window.history.scrollRestoration = 'manual';
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    let scrollTimer: ReturnType<typeof setTimeout> | undefined;
    let hideTimer: ReturnType<typeof setTimeout> | undefined;

    if (location.hash) {
      const targetId = location.hash.slice(1);
      const tryScrollToHash = (attemptsLeft: number) => {
        if (cancelled) return;
        const el = document.getElementById(targetId);
        if (el) {
          el.scrollIntoView({ behavior: 'smooth', block: 'start' });
        } else if (attemptsLeft > 0) {
          scrollTimer = setTimeout(() => tryScrollToHash(attemptsLeft - 1), 60);
        }
      };
      requestAnimationFrame(() => tryScrollToHash(6));
    } else {
      window.scrollTo({ top: 0, left: 0, behavior: 'auto' });
      document.documentElement.scrollTop = 0;
      document.body.scrollTop = 0;
    }

    if (isInitialMountRef.current) {
      isInitialMountRef.current = false;
    } else {
      queueMicrotask(() => {
        if (cancelled) return;
        setBarKey((k) => k + 1);
        setBarVisible(true);
      });
      hideTimer = setTimeout(() => {
        if (!cancelled) setBarVisible(false);
      }, 380);
    }

    return () => {
      cancelled = true;
      if (scrollTimer) clearTimeout(scrollTimer);
      if (hideTimer) clearTimeout(hideTimer);
    };
  }, [location.pathname, location.search, location.hash, location.key]);

  return (
    <AnimatePresence>
      {barVisible && (
        <motion.div
          key={barKey}
          aria-hidden="true"
          className="fixed top-0 left-0 right-0 z-[100] h-[3px] origin-left bg-gradient-to-r from-cyan-500 via-teal-400 to-blue-500 shadow-[0_0_10px_rgba(6,182,212,0.55)] pointer-events-none"
          initial={{ scaleX: 0, opacity: 1 }}
          animate={{ scaleX: [0, 0.72, 1], opacity: [1, 1, 0] }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.36, ease: 'easeOut', times: [0, 0.65, 1] }}
        />
      )}
    </AnimatePresence>
  );
};

export default RouteTransitionManager;
