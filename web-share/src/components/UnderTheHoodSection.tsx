import { useState } from 'react';
import { motion, useReducedMotion } from 'motion/react';
import { ChevronDown, ExternalLink } from 'lucide-react';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';

const TECH_ROWS = [
  {
    label: '19 Gradle modules',
    detail:
      'Separate modules for innertube, playback, audio-dsp, dsp-core, usbaudio, 8 lyrics providers (kugou, lrclib, betterlyrics, simpmusic, youlyplus, paxsenixlyrics, unison, platform), and 4 Canvas/video sources.',
  },
  {
    label: 'Failover with guardrails',
    detail:
      'Bounded timeouts, 64 KB Range bitrate probes, persisted 45–60 s circuit-breaker cooldowns, JioSaavn AAC failover, and manual source pinning in VersionPickerSheet.',
  },
  {
    label: 'Low-waste podcast sync',
    detail:
      'UULF Atom RSS feeds with If-None-Match / 304 responses, >= 61 s Shorts filtering, SpokenContentPurityGate, 2-way YouTube follow sync (UC... IDs), and Wi-Fi-only N+1 head prefetch.',
  },
  {
    label: 'Verified delta updates',
    detail:
      'CADPAT01 binary patches (scripts/prepare_release.py + ApkDeltaPatcher.kt), HTTP Range resume, base/target SHA-256 verification, signing-cert matching via PackageManager, and full-APK fallback.',
  },
  {
    label: 'Privacy by inspection',
    detail:
      'Local Room listening stats, cloud-backup exclusions (data_extraction_rules.xml), HTTPS-only network_security_config.xml, opt-in default-OFF crash reporting, and SecretRedactor.kt stripping cookies, tokens, emails, and private IPs.',
  },
] as const;

export function UnderTheHoodSection() {
  const [open, setOpen] = useState(false);
  const prefersReduced = useReducedMotion();

  return (
    <section
      id="under-the-hood"
      aria-labelledby="hood-heading"
      className="scroll-mt-24 mx-auto max-w-[920px] px-5 py-12 sm:px-6 sm:py-16"
    >
      <BlurFade>
        <div className="rounded-[24px] border border-[rgba(196,181,253,0.14)] bg-[#111018] p-6 sm:p-8">
          <div className="flex flex-col items-start justify-between gap-4 sm:flex-row sm:items-center">
            <div>
              <span className="font-mono-meta text-[11.5px] uppercase text-[#c084fc]">
                Under the hood · GPLv3
              </span>
              <h2
                id="hood-heading"
                className="mt-1.5 text-[clamp(22px,3vw,30px)] font-extrabold leading-[1.12] tracking-[-0.03em] text-[#ffffff]"
              >
                <MaskReveal inView lines={[{ text: 'Built to be read, not just downloaded.' }]} />
              </h2>
              <p className="mt-2 max-w-[54ch] text-[14.5px] leading-[1.58] text-[#b3b3b3]">
                Forked from Echo Music (descended from Metrolist). Both upstream projects are credited right in the repo.
              </p>
            </div>

            <button
              type="button"
              aria-expanded={open}
              aria-controls="hood-details"
              onClick={() => setOpen((prev) => !prev)}
              className="tactile-press inline-flex min-h-[44px] shrink-0 items-center gap-2 rounded-full border border-[rgba(196,181,253,0.2)] bg-[#171521] px-5 text-[13.5px] font-semibold text-[#ffffff] transition-colors hover:border-[#1ed760]/45"
            >
              <span>{open ? 'Hide specs' : 'Technical details'}</span>
              <motion.span
                animate={{ rotate: open ? 180 : 0 }}
                transition={prefersReduced ? { duration: 0 } : { type: 'spring', stiffness: 360, damping: 28 }}
                aria-hidden="true"
                className="text-[#1ed760]"
              >
                <ChevronDown size={16} strokeWidth={2.2} />
              </motion.span>
            </button>
          </div>

          <div
            id="hood-details"
            aria-hidden={!open}
            data-open={open ? 'true' : 'false'}
            className="accordion-grid"
          >
            <div>
              <dl className="mt-6 divide-y divide-[rgba(255,255,255,0.08)] border-t border-[rgba(255,255,255,0.08)]">
                {TECH_ROWS.map((row) => (
                  <div key={row.label} className="grid grid-cols-1 gap-1.5 py-4 sm:grid-cols-[200px_1fr] sm:gap-6">
                    <dt className="font-mono-meta text-[12.5px] font-semibold text-[#1ed760]">
                      {row.label}
                    </dt>
                    <dd className="text-[14px] leading-[1.58] text-[#c4c0d2]">
                      {row.detail}
                    </dd>
                  </div>
                ))}
              </dl>

              <div className="mt-5 flex flex-wrap items-center gap-5 border-t border-[rgba(255,255,255,0.08)] pt-5 text-[13.5px] font-semibold">
                <a
                  href="https://github.com/ShivanshSingh158/cadence"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 text-[#1ed760] hover:text-[#ffffff]"
                >
                  <span>Inspect source on GitHub</span>
                  <ExternalLink size={14} strokeWidth={2} aria-hidden="true" />
                </a>
                <a
                  href="https://github.com/EchoMusicApp/Echo-Music"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 text-[#b3b3b3] hover:text-[#ffffff]"
                >
                  <span>Upstream Echo Music</span>
                  <ExternalLink size={13} strokeWidth={2} aria-hidden="true" />
                </a>
              </div>
            </div>
          </div>
        </div>
      </BlurFade>
    </section>
  );
}
