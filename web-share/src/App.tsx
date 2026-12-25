import { useCallback, useState } from 'react';
import { AnimatePresence, MotionConfig, motion } from 'motion/react';
import { MotionPlaybackProvider } from './context/MotionPlaybackContext';
import { AmbientBackdrop } from './components/AmbientBackdrop';
import { FloatingMiniPlayerDock } from './components/FloatingMiniPlayerDock';
import { SmoothScrollProvider } from './components/SmoothScrollProvider';
import { ScrollProgressHeader } from './components/ScrollProgressHeader';
import { AmbientHero } from './components/AmbientHero';
import { TrustAndProblem } from './components/TrustAndProblem';
import { PhoneMarquee } from './components/PhoneMarquee';
import { CapabilitiesAndOrb } from './components/CapabilitiesAndOrb';
import { StickyDeck } from './components/StickyDeck';
import { BentoGrid } from './components/BentoGrid';
import { MomentsBand } from './components/MomentsBand';
import { HowItWorks } from './components/HowItWorks';
import { ReleaseCenterpiece } from './components/ReleaseCenterpiece';
import { FaqSection, SiteFooter } from './components/FaqAndFooter';
import { DownloadPage } from './pages/DownloadPage';
import { ChangelogPage } from './pages/ChangelogPage';
import { VerifyPage } from './pages/VerifyPage';
import { useReleaseManifest } from './hooks/useReleaseManifest';
import { useRoute } from './hooks/useRoute';

export default function App() {
  const { release, status } = useReleaseManifest();
  const { route, navigate } = useRoute();
  const [liveMessage, setLiveMessage] = useState('');

  const announce = useCallback((msg: string) => {
    setLiveMessage('');
    window.setTimeout(() => setLiveMessage(msg), 20);
  }, []);

  return (
    <MotionConfig reducedMotion="user">
      <MotionPlaybackProvider onAnnounce={announce}>
        <SmoothScrollProvider>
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
                  <TrustAndProblem release={release} />
                  <PhoneMarquee />
                  <CapabilitiesAndOrb />
                  <StickyDeck onAnnounce={announce} />
                  <BentoGrid />
                  <MomentsBand />
                  <HowItWorks onNavigate={navigate} />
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
        </SmoothScrollProvider>
      </MotionPlaybackProvider>
    </MotionConfig>
  );
}
