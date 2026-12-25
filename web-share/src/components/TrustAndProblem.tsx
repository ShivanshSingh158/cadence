import { motion, useReducedMotion } from 'motion/react';
import { EyeOff, KeyRound, RefreshCw, ShieldCheck } from 'lucide-react';
import { PROBLEM_CONTRAST, TRUST_ITEMS, type ReleaseManifest } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';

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
      <section aria-label="Build trust details" className="border-y border-[rgba(255, 255, 255,0.1)] py-10">
        <div className="mx-auto grid max-w-[1160px] grid-cols-2 gap-x-6 gap-y-8 px-5 sm:px-6 lg:grid-cols-4 lg:gap-10">
          {TRUST_ITEMS.map((item, idx) => {
            const Icon = TRUST_ICONS[item.id];
            const detail =
              item.id === 'cadence'
                ? `Latest v${release.latestVersionName} · ${release.sizeMb} MB`
                : item.detail;
            return (
              <BlurFade key={item.id} delay={idx * 0.05} yOffset={12}>
                <div className="group flex flex-col items-start gap-2.5">
                  <Icon
                    size={22}
                    strokeWidth={2}
                    className="text-[#1ed760] transition-transform duration-200 group-hover:scale-110"
                    aria-hidden="true"
                  />
                  <div>
                    <div className="text-[15px] font-bold tracking-[-0.015em] text-[#ffffff]">
                      {item.label}
                    </div>
                    <p className="mt-0.5 text-[13px] leading-[1.45] text-[#b3b3b3] tabular-slashed">
                      {detail}
                    </p>
                  </div>
                </div>
              </BlurFade>
            );
          })}
        </div>
      </section>

      <section className="mx-auto max-w-[1160px] px-5 py-14 sm:px-6 sm:py-16">
        <div className="mx-auto mb-10 max-w-[680px] text-center">
          <h2 className="text-[clamp(30px,4.6vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
            <MaskReveal
              inView
              lines={[
                { text: 'Music apps got louder.' },
                { text: 'Listening got harder.', accent: true },
              ]}
            />
          </h2>
        </div>

        <div className="grid grid-cols-1 gap-10 md:grid-cols-3 md:gap-12">
          {PROBLEM_CONTRAST.map((row, idx) => (
            <BlurFade key={row.problem} delay={idx * 0.08}>
              <article className="group flex h-full flex-col">
                <motion.div
                  aria-hidden="true"
                  initial={prefersReduced ? { scaleX: 1 } : { scaleX: 0 }}
                  whileInView={{ scaleX: 1 }}
                  viewport={{ once: true, amount: 0.3 }}
                  transition={{ duration: 0.65, delay: idx * 0.1, ease: [0.22, 1, 0.36, 1] }}
                  className="mb-6 h-px w-full origin-left bg-gradient-to-r from-[#1ed760]/80 via-[#1db954]/35 to-transparent transition-opacity group-hover:opacity-100"
                />
                <span className="text-[13px] font-bold text-[#1ed760] tabular-slashed">
                  0{idx + 1}
                </span>
                <h3 className="mt-2.5 text-[22px] font-extrabold leading-[1.18] tracking-[-0.025em] text-[#ffffff]">
                  {row.problem}
                </h3>
                <p className="mt-2.5 text-[15px] leading-[1.58] text-[#b3b3b3]">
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
