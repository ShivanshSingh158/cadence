import { useCallback, useState } from 'react';
import { AnimatePresence, MotionConfig, motion } from 'motion/react';
import { MotionPlaybackProvider } from './context/MotionPlaybackContext';
import { SmoothScrollProvider } from './components/SmoothScrollProvider';
import { GlobalCanvas } from './components/GlobalCanvas';
import { StudioRail } from './components/StudioRail';
import { StudioTopBar } from './components/StudioTopBar';
import { KineticRibbon } from './components/KineticRibbon';
import { HeroStage } from './components/chapters/HeroStage';
import { ChapterInterlude } from './components/chapters/ChapterInterlude';
import { ExperienceChapter } from './components/chapters/ExperienceChapter';
import { PrinciplesChapter } from './components/chapters/PrinciplesChapter';
import { StudioListeningDeck } from './components/chapters/StudioListeningDeck';
import { ReleaseTimelineChapter } from './components/chapters/ReleaseTimelineChapter';
import { RoadmapChapter } from './components/chapters/RoadmapChapter';
import { StudioFinale } from './components/chapters/StudioFinale';
import { DownloadPage } from './pages/DownloadPage';
import { ChangelogPage } from './pages/ChangelogPage';
import { VerifyPage } from './pages/VerifyPage';
import { RIBBON_ONE, RIBBON_TWO } from './data/siteContent';
import { useReleaseManifest } from './hooks/useReleaseManifest';
import { useRoute } from './hooks/useRoute';

export default function App() {
  const { release } = useReleaseManifest();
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

          <GlobalCanvas />
          <StudioRail route={route} onNavigate={navigate} />
          <StudioTopBar route={route} onNavigate={navigate} />

          {/* Fluid stage offset cleanly past persistent 72px left rail on lg+ */}
          <div className="min-h-[100svh] lg:pl-[72px]">
            <main>
              <AnimatePresence mode="wait">
                {route === '/' && (
                  <motion.div
                    key="home"
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    exit={{ opacity: 0 }}
                    transition={{ duration: 0.22 }}
                  >
                    <HeroStage release={release} onNavigate={navigate} />
                    <KineticRibbon text={RIBBON_ONE} />
                    <ChapterInterlude />
                    <ExperienceChapter />
                    <PrinciplesChapter />
                    <StudioListeningDeck release={release} />
                    <KineticRibbon text={RIBBON_TWO} />
                    <ReleaseTimelineChapter release={release} onNavigate={navigate} />
                    <RoadmapChapter />
                  </motion.div>
                )}

                {route === '/download' && (
                  <motion.div
                    key="download"
                    initial={{ opacity: 0, y: 12 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: -8 }}
                    transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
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
                    initial={{ opacity: 0, y: 12 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: -8 }}
                    transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <ChangelogPage release={release} onNavigate={navigate} />
                  </motion.div>
                )}

                {route === '/verify' && (
                  <motion.div
                    key="verify"
                    initial={{ opacity: 0, y: 12 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: -8 }}
                    transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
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

            <StudioFinale onNavigate={navigate} />
          </div>
        </SmoothScrollProvider>
      </MotionPlaybackProvider>
    </MotionConfig>
  );
}
