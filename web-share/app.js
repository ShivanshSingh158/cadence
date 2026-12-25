(function () {
  const prefersReducedMotion =
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const supportsScrollTimeline =
    typeof CSS !== 'undefined' &&
    typeof CSS.supports === 'function' &&
    CSS.supports('(animation-timeline: scroll()) and (animation-range: 0% 100%)');

  const supportsViewTimeline =
    typeof CSS !== 'undefined' &&
    typeof CSS.supports === 'function' &&
    CSS.supports('(animation-timeline: view()) and (animation-range: entry)');

  // 1. Sticky header fallback (for browsers without native scroll-driven animations)
  const header = document.querySelector('.topbar');
  if (header) {
    const syncStuckState = () => {
      header.classList.toggle('is-stuck', window.scrollY > 24);
      if (!supportsScrollTimeline && !prefersReducedMotion) {
        const startH = 76;
        const endH = 62;
        const pct = Math.min(1, Math.max(0, window.scrollY / 140));
        header.style.height = `${startH - (startH - endH) * pct}px`;
      }
    };
    window.addEventListener('scroll', syncStuckState, { passive: true });
    syncStuckState();
  }

  // 2. Scroll progress bar fallback (native CSS handles modern browsers)
  const progressBar = document.querySelector('.scroll-progress');
  if (progressBar && !supportsScrollTimeline && !prefersReducedMotion) {
    const syncProgress = () => {
      const scrollable = document.documentElement.scrollHeight - window.innerHeight;
      const pct = scrollable > 0 ? Math.min(1, Math.max(0, window.scrollY / scrollable)) : 0;
      progressBar.style.transform = `scaleX(${pct})`;
    };
    window.addEventListener('scroll', syncProgress, { passive: true });
    syncProgress();
  }

  // 3. Phone showcase fan parallax fallback via IntersectionObserver + passive scroll listener
  const fanWrapper = document.querySelector('.phone-fan-wrapper');
  const fanCards = document.querySelectorAll('.fan-card');
  if (fanWrapper && fanCards.length > 0 && !supportsViewTimeline && !prefersReducedMotion) {
    const offsets = [52, 24, 0, 28, 56];
    let active = false;

    const onFanScroll = () => {
      if (!active) return;
      const rect = fanWrapper.getBoundingClientRect();
      const winH = window.innerHeight || 1;
      const total = rect.height + winH;
      const pct = Math.min(1, Math.max(0, (winH - rect.top) / total));
      fanCards.forEach((card, i) => {
        const startY = offsets[i] ?? 24;
        const y = startY * (1 - pct * 1.45);
        card.style.transform = `translateY(${y.toFixed(1)}px)`;
      });
    };

    if ('IntersectionObserver' in window) {
      const obs = new IntersectionObserver(
        (entries) => {
          entries.forEach((entry) => {
            active = entry.isIntersecting;
            if (active) {
              window.addEventListener('scroll', onFanScroll, { passive: true });
              onFanScroll();
            } else {
              window.removeEventListener('scroll', onFanScroll);
            }
          });
        },
        { threshold: 0 },
      );
      obs.observe(fanWrapper);
    }
  }

  // 4. Live release hydration from /api/version (explicit loading -> loaded/error states)
  function formatDate(raw) {
    if (!raw) return '';
    const m = String(raw).match(/^(\d{4})-(\d{2})-(\d{2})$/);
    if (!m) return raw;
    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    const name = months[Number(m[2]) - 1];
    return name ? `${Number(m[3])} ${name} ${m[1]}` : raw;
  }

  const versionTargets = document.querySelectorAll('[data-version-name]');
  if (versionTargets.length > 0) {
    const ctaBtn = document.querySelector('[data-primary-download]');
    fetch('/api/version', { headers: { Accept: 'application/json' } })
      .then((res) => (res.ok ? res.json() : Promise.reject(new Error(`HTTP ${res.status}`))))
      .then((data) => {
        if (!data || !data.latestVersionName) return;
        const ver = `v${data.latestVersionName}`;
        versionTargets.forEach((el) => {
          el.textContent = ver;
        });
        if (data.sizeMb) {
          document.querySelectorAll('[data-version-size]').forEach((el) => {
            el.textContent = `${data.sizeMb} MB`;
          });
        }
        const dateStr = formatDate(data.releaseDate);
        if (dateStr) {
          document.querySelectorAll('[data-version-date]').forEach((el) => {
            el.textContent = dateStr;
          });
        }
        const summaryEl = document.querySelector('[data-version-message]');
        if (summaryEl && data.message) {
          summaryEl.textContent = data.message;
        }
        const listEl = document.querySelector('[data-changelog-list]');
        if (listEl && Array.isArray(data.changelog) && data.changelog.length > 0) {
          const items = Array.isArray(data.changelog[0].items) ? data.changelog[0].items : [];
          if (items.length > 0) {
            listEl.innerHTML = '';
            items.forEach((text) => {
              const li = document.createElement('li');
              li.textContent = text;
              listEl.appendChild(li);
            });
          }
        }
        if (ctaBtn) {
          if (data.apkUrl) {
            ctaBtn.setAttribute('href', '/download?direct=1');
            ctaBtn.removeAttribute('aria-disabled');
            ctaBtn.removeAttribute('data-state');
          } else {
            ctaBtn.setAttribute('aria-disabled', 'true');
            ctaBtn.setAttribute('data-state', 'error');
            ctaBtn.textContent = 'Release pending';
          }
        }
      })
      .catch(() => {
        // Keep clean static fallback copy cleanly on offline/error
      });
  }

  // 5. Accessible clipboard copy for SHA-256 checksum on /download
  document.querySelectorAll('[data-copy]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const val = btn.getAttribute('data-copy') || '';
      if (!val || !navigator.clipboard) return;
      btn.setAttribute('data-state', 'loading');
      navigator.clipboard
        .writeText(val)
        .then(() => {
          btn.removeAttribute('data-state');
          const orig = btn.textContent;
          btn.textContent = 'Copied';
          setTimeout(() => {
            btn.textContent = orig;
          }, 1800);
        })
        .catch(() => {
          btn.setAttribute('data-state', 'error');
          btn.textContent = 'Copy failed';
        });
    });
  });
})();
