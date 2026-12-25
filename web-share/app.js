(function () {
  const prefersReducedMotion =
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const liveRegion = document.querySelector('[data-live-status]');
  function announce(msg) {
    if (!liveRegion) return;
    liveRegion.textContent = '';
    window.setTimeout(() => {
      liveRegion.textContent = msg;
    }, 20);
  }

  // 1. Dynamic copyright year
  const currentYear = String(new Date().getFullYear());
  document.querySelectorAll('[data-year]').forEach((el) => {
    el.textContent = currentYear;
  });

  // 2. Sticky header state
  const header = document.querySelector('.topbar');
  if (header) {
    const syncStuckState = () => {
      header.classList.toggle('is-stuck', window.scrollY > 24);
    };
    window.addEventListener('scroll', syncStuckState, { passive: true });
    syncStuckState();
  }

  // 3. Scroll progress bar
  const progressBar = document.querySelector('.scroll-progress');
  if (progressBar && !prefersReducedMotion) {
    const syncProgress = () => {
      const scrollable = document.documentElement.scrollHeight - window.innerHeight;
      const pct = scrollable > 0 ? Math.min(1, Math.max(0, window.scrollY / scrollable)) : 0;
      progressBar.style.transform = `scaleX(${pct})`;
    };
    window.addEventListener('scroll', syncProgress, { passive: true });
    syncProgress();
  }

  // 4. Accessible clipboard copy for SHA-256 checksum on /download
  document.querySelectorAll('[data-copy]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const val = btn.getAttribute('data-copy') || '';
      if (!val || !navigator.clipboard) {
        announce('Clipboard copy unavailable.');
        return;
      }
      btn.setAttribute('data-state', 'loading');
      navigator.clipboard
        .writeText(val)
        .then(() => {
          btn.removeAttribute('data-state');
          const orig = btn.textContent;
          btn.textContent = 'Copied';
          announce('SHA-256 checksum copied to clipboard.');
          window.setTimeout(() => {
            btn.textContent = orig;
          }, 1800);
        })
        .catch(() => {
          btn.setAttribute('data-state', 'error');
          btn.textContent = 'Copy failed';
          announce('Failed to copy checksum.');
        });
    });
  });
})();
