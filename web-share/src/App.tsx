import { Suspense, lazy, useCallback, useState } from 'react';
import { AnimatePresence, MotionConfig, motion } from 'motion/react';
import { MotionPlaybackProvider } from './context/MotionPlaybackContext';
import { AmbientBackdrop } from './components/AmbientBackdrop';
import { FloatingMiniPlayerDock } from './components/FloatingMiniPlayerDock';
import { SmoothScrollProvider } from './components/SmoothScrollProvider';
import { ScrollProgressHeader } from './components/ScrollProgressHeader';
import { AmbientHero } from './components/AmbientHero';
import { PhoneMarquee } from './components/PhoneMarquee';
import { CapabilitiesAndOrb } from './components/CapabilitiesAndOrb';
import { StickyDeck } from './components/StickyDeck';
import { MomentsBand } from './components/MomentsBand';
import { StudioDeckSection } from './components/StudioDeckSection';
import { ReleaseCenterpiece } from './components/ReleaseCenterpiece';
import { FaqSection, SiteFooter } from './components/FaqAndFooter';
import { DownloadPage } from './pages/DownloadPage';
import { ChangelogPage } from './pages/ChangelogPage';
import { VerifyPage } from './pages/VerifyPage';
import { useReleaseManifest } from './hooks/useReleaseManifest';
import { useRoute } from './hooks/useRoute';

const AdminPage = lazy(() =>
  import('./pages/AdminPage').then((m) => ({ default: m.AdminPage }))
);

function AppContent() {
  const { release, status } = useReleaseManifest();
  const { route, navigate } = useRoute();
  const [liveMessage, setLiveMessage] = useState('');

  const announce = useCallback((msg: string) => {
    setLiveMessage('');
    window.setTimeout(() => setLiveMessage(msg), 20);
  }, []);

  if (route === '/admin') {
    return (
      <MotionPlaybackProvider onAnnounce={announce}>
        <div role="status" aria-live="polite" className="sr-only">
          {liveMessage}
        </div>
        <AmbientBackdrop />
        <Suspense
          fallback={
            <div className="flex min-h-[100svh] items-center justify-center">
              <div className="h-9 w-9 animate-spin rounded-full border-2 border-[rgba(196,181,253,0.18)] border-t-[#1ed760]" />
            </div>
          }
        >
          <AdminPage onNavigate={navigate} onAnnounce={announce} />
        </Suspense>
      </MotionPlaybackProvider>
    );
  }

  return (
    <MotionPlaybackProvider onAnnounce={announce}>
      <a href="#main-heading" className="skip-link">
        Skip to main content
      </a>

      <div role="status" aria-live="polite" className="sr-only">
        {liveMessage}
      </div>

      <AmbientBackdrop />
      <ScrollProgressHeader route={route} onNavigate={navigate} />

          <main>
            <AnimatePresence mode="wait">
              {route === '/' && (
                <motion.div
                  key="home"
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: 0.2 }}
                >
                  <AmbientHero release={release} onNavigate={navigate} />
                  <PhoneMarquee />
                  <StickyDeck onAnnounce={announce} />
                  <MomentsBand />
                  <StudioDeckSection release={release} onNavigate={navigate} />
                  <CapabilitiesAndOrb />
                  <ReleaseCenterpiece
                    release={release}
                    status={status}
                    onNavigate={navigate}
                  />
                  <FaqSection />
                </motion.div>
              )}

              {route === '/download' && (
                <motion.div
                  key="download"
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -10 }}
                  transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                >
                  <DownloadPage
                    release={release}
                    onNavigate={navigate}
                    onAnnounce={announce}
                  />
                </motion.div>
              )}

              {route === '/changelog' && (
                <motion.div
                  key="changelog"
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -10 }}
                  transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                >
                  <ChangelogPage release={release} onNavigate={navigate} />
                </motion.div>
              )}

              {route === '/verify' && (
                <motion.div
                  key="verify"
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -10 }}
                  transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                >
                  <VerifyPage
                    release={release}
                    onNavigate={navigate}
                    onAnnounce={announce}
                  />
                </motion.div>
              )}
            </AnimatePresence>
          </main>

          {route === '/' && <FloatingMiniPlayerDock />}

      <SiteFooter onNavigate={navigate} />
    </MotionPlaybackProvider>
  );
}

export default function App() {
  return (
    <MotionConfig reducedMotion="user">
      <SmoothScrollProvider>
        <AppContent />
      </SmoothScrollProvider>
    </MotionConfig>
  );
}
