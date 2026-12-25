import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { useReducedMotion } from 'motion/react';

interface MotionPlaybackContextValue {
  isPlaying: boolean;
  prefersReduced: boolean;
  togglePlaying: () => void;
  setPlaying: (next: boolean) => void;
}

const MotionPlaybackContext = createContext<MotionPlaybackContextValue>({
  isPlaying: true,
  prefersReduced: false,
  togglePlaying: () => {},
  setPlaying: () => {},
});

export function MotionPlaybackProvider({
  children,
  onAnnounce,
}: {
  children: ReactNode;
  onAnnounce?: (msg: string) => void;
}) {
  const prefersReduced = Boolean(useReducedMotion());
  const [isPlaying, setIsPlaying] = useState(!prefersReduced);

  useEffect(() => {
    if (prefersReduced) setIsPlaying(false);
  }, [prefersReduced]);

  const setPlaying = useCallback((next: boolean) => {
    setIsPlaying(next);
  }, []);

  const togglePlaying = useCallback(() => {
    setIsPlaying((prev) => {
      const next = !prev;
      onAnnounce?.(next ? 'Ambient motion playing.' : 'Ambient motion paused.');
      return next;
    });
  }, [onAnnounce]);

  const value = useMemo(
    () => ({ isPlaying, prefersReduced, togglePlaying, setPlaying }),
    [isPlaying, prefersReduced, togglePlaying, setPlaying]
  );

  return (
    <MotionPlaybackContext.Provider value={value}>
      {children}
    </MotionPlaybackContext.Provider>
  );
}

export function useMotionPlayback() {
  return useContext(MotionPlaybackContext);
}
