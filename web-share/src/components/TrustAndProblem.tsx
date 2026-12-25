import { motion, useReducedMotion } from 'motion/react';
import { EyeOff, KeyRound, RefreshCw, ShieldCheck } from 'lucide-react';
import { PROBLEM_CONTRAST, TRUST_ITEMS, type ReleaseManifest } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';

const TRUST_ICONS = {
  signed: KeyRound,
  sha256: ShieldCheck,
  cadence: RefreshCw,
  privacy: EyeOff,
} as const;

export function TrustAndProblem({ release }: { release: ReleaseManifest }) {
  const prefersReduced = useReducedMotion();

  return (
    <>
      {/* Open borderless typographic Trust Strip (zero stacked boxes, bare green icons) */}
      <section aria-label="Build trust details" className="border-y border-[rgba(196,181,253,0.08)] py-10">
        <div className="mx-auto grid max-w-[1160px] grid-cols-2 gap-x-6 gap-y-8 px-5 sm:px-6 lg:grid-cols-4 lg:gap-10">
          {TRUST_ITEMS.map((item, idx) => {
            const Icon = TRUST_ICONS[item.id];
            const detail =
              item.id === 'cadence'
                ? `Latest v${release.latestVersionName} · ${release.sizeMb} MB`
                : item.detail;
            return (
              <BlurFade key={item.id} delay={idx * 0.05} yOffset={12}>
                <div className="flex flex-col items-start gap-2.5">
                  <Icon size={22} strokeWidth={2} className="text-[#1ed760]" aria-hidden="true" />
                  <div>
                    <div className="text-[15px] font-bold tracking-[-0.015em] text-[#f8f7fc]">
                      {item.label}
                    </div>
                    <p className="mt-0.5 text-[13px] leading-[1.45] text-[#a7a3b8] tabular-slashed">
                      {detail}
                    </p>
                  </div>
                </div>
              </BlurFade>
            );
          })}
        </div>
      </section>

      {/* Open 3-column Problem Contrast with animated top hairline rule (zero boxes) */}
      <section className="mx-auto max-w-[1160px] px-5 py-24 sm:px-6">
        <BlurFade className="mx-auto mb-14 max-w-[660px] text-center">
          <h2 className="text-[clamp(30px,4.6vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#f8f7fc]">
            Music apps got louder. Listening got harder.
          </h2>
        </BlurFade>

        <div className="grid grid-cols-1 gap-10 md:grid-cols-3 md:gap-12">
          {PROBLEM_CONTRAST.map((row, idx) => (
            <BlurFade key={row.problem} delay={idx * 0.08}>
              <article className="flex h-full flex-col">
                <motion.div
                  aria-hidden="true"
                  initial={prefersReduced ? { scaleX: 1 } : { scaleX: 0 }}
                  whileInView={{ scaleX: 1 }}
                  viewport={{ once: true, amount: 0.3 }}
                  transition={{ duration: 0.65, delay: idx * 0.1, ease: [0.22, 1, 0.36, 1] }}
                  className="mb-6 h-px w-full origin-left bg-gradient-to-r from-[#1ed760]/70 via-[rgba(196,181,253,0.22)] to-transparent"
                />
                <span className="text-[13px] font-bold text-[#a7a3b8] tabular-slashed">
                  0{idx + 1}
                </span>
                <h3 className="mt-2.5 text-[22px] font-extrabold leading-[1.18] tracking-[-0.025em] text-[#f8f7fc]">
                  {row.problem}
                </h3>
                <p className="mt-2.5 text-[15px] leading-[1.58] text-[#a7a3b8]">
                  {row.cost}
                </p>
                <p className="mt-5 text-[15px] font-semibold leading-[1.5] text-[#1ed760]">
                  {row.fix}
                </p>
              </article>
            </BlurFade>
          ))}
        </div>
      </section>
    </>
  );
}
