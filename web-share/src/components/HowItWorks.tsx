import { ArrowRight } from 'lucide-react';
import { HOW_IT_WORKS_STEPS } from '../data/siteContent';
import { AppLink } from './AppLink';
import { BlurFade } from './ui/BlurFade';

export function HowItWorks({ onNavigate }: { onNavigate: (href: string) => void }) {
  return (
    <section id="how-it-works" className="mx-auto max-w-[1160px] px-5 py-24 sm:px-6">
      <BlurFade className="mx-auto mb-16 max-w-[640px] text-center">
        <h2 className="text-[clamp(30px,4.6vw,48px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#f8f7fc]">
          Three steps to a calmer player
        </h2>
      </BlurFade>

      {/* Open frameless numbered steps */}
      <div className="grid grid-cols-1 gap-10 md:grid-cols-3 md:gap-12">
        {HOW_IT_WORKS_STEPS.map((step, idx) => (
          <BlurFade key={step.num} delay={idx * 0.07}>
            <article className="flex h-full flex-col gap-3 border-t border-[rgba(196,181,253,0.12)] pt-6">
              <span className="text-[14px] font-bold text-[#1ed760] tabular-slashed">
                {step.num}
              </span>
              <h3 className="text-[21px] font-bold tracking-[-0.02em] text-[#f8f7fc]">
                {step.title}
              </h3>
              <p className="text-[15px] leading-[1.55] text-[#a7a3b8]">{step.body}</p>
            </article>
          </BlurFade>
        ))}
      </div>

      <div className="mt-10 text-center">
        <AppLink
          href="/download"
          onNavigate={onNavigate}
          className="inline-flex min-h-[44px] items-center gap-2 rounded-full px-4 text-[14px] font-semibold text-[#1ed760] transition-colors hover:bg-[rgba(30,215,96,0.08)]"
        >
          <span>Open download hub and checksum</span>
          <ArrowRight size={15} strokeWidth={2.2} aria-hidden="true" />
        </AppLink>
      </div>
    </section>
  );
}
