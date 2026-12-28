import { useCallback, useEffect, useState } from 'react';
import { useLenis } from 'lenis/react';

export type AppRoute = '/' | '/download' | '/changelog' | '/verify' | '/admin';

function normalizePath(pathname: string): AppRoute {
  const clean = pathname.replace(/\/+$/, '') || '/';
  if (clean === '/download') return '/download';
  if (clean === '/changelog') return '/changelog';
  if (clean === '/verify') return '/verify';
  if (clean === '/admin' || clean === '/admin.html') return '/admin';
  return '/';
}

export function isAppRouteHref(href: string): boolean {
  if (!href.startsWith('/')) return false;
  if (href.startsWith('/api/') || href.startsWith('/.well-known/') || href.includes('direct=1')) {
    return false;
  }
  const [pathOnly] = href.split('#');
  const clean = pathOnly.replace(/\/+$/, '') || '/';
  return (
    clean === '/' ||
    clean === '/download' ||
    clean === '/changelog' ||
    clean === '/verify' ||
    clean === '/admin'
  );
}

export function useRoute() {
  const lenis = useLenis();
  const [route, setRoute] = useState<AppRoute>(() =>
    typeof window === 'undefined' ? '/' : normalizePath(window.location.pathname)
  );

  useEffect(() => {
    const onPop = () => {
      setRoute(normalizePath(window.location.pathname));
    };
    window.addEventListener('popstate', onPop);
    return () => window.removeEventListener('popstate', onPop);
  }, []);

  const navigate = useCallback(
    (href: string) => {
      if (typeof window === 'undefined') return;
      const [rawPath, hash] = href.split('#');
      const nextRoute = normalizePath(rawPath || '/');
      const currentFull = `${normalizePath(window.location.pathname)}${window.location.hash}`;
      const targetFull = `${nextRoute}${hash ? `#${hash}` : ''}`;

      if (currentFull !== targetFull) {
        window.history.pushState({}, '', targetFull);
      }
      setRoute(nextRoute);

      if (hash) {
        window.setTimeout(() => {
          const el = document.getElementById(hash);
          if (!el) return;
          if (lenis) {
            lenis.scrollTo(el, { offset: -88, duration: 0.85 });
          } else {
            el.scrollIntoView({ behavior: 'smooth', block: 'start' });
          }
        }, 60);
      } else if (lenis) {
        lenis.scrollTo(0, { immediate: true });
      } else {
        window.scrollTo({ top: 0, behavior: 'auto' });
      }
    },
    [lenis]
  );

  return { route, navigate };
}
