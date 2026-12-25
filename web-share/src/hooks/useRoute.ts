import { useCallback, useEffect, useState } from 'react';

export type AppRoute = '/' | '/download' | '/changelog' | '/verify';

function normalizePath(pathname: string): AppRoute {
  const clean = pathname.replace(/\/+$/, '') || '/';
  if (clean === '/download') return '/download';
  if (clean === '/changelog') return '/changelog';
  if (clean === '/verify') return '/verify';
  return '/';
}

export function isAppRouteHref(href: string): boolean {
  if (!href.startsWith('/')) return false;
  if (href.startsWith('/api/') || href.startsWith('/.well-known/') || href.includes('direct=1')) {
    return false;
  }
  const [pathOnly] = href.split('#');
  const clean = pathOnly.replace(/\/+$/, '') || '/';
  return clean === '/' || clean === '/download' || clean === '/changelog' || clean === '/verify';
}

export function useRoute() {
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

  const navigate = useCallback((href: string) => {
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
        if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }, 60);
    } else {
      window.scrollTo({ top: 0, behavior: 'auto' });
    }
  }, []);

  return { route, navigate };
}
