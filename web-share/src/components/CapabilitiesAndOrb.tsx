import { Ban, BarChart2, DownloadCloud, Shuffle } from 'lucide-react';
import { CAPABILITIES } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { CadenceLogo } from './CadenceLogo';

const CAP_ICONS = {
  'ad-free': Ban,
  bitrate: BarChart2,
  offline: DownloadCloud,
  control: Shuffle,
} as const;

export function CapabilitiesAndOrb() {
  return (
    <section className="mx-auto max-w-[1160px] px-5 py-24 sm:px-6">
      <BlurFade className="mx-auto mb-16 flex max-w-[660px] flex-col items-center text-center">
        <div className="mb-3 inline-flex items-center gap-2 text-[14px] font-semibold text-[#f8f7fc]">
          <CadenceLogo size={20} />
          <span>Cadence Music</span>
        </div>
        <h2 className="text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#f8f7fc]">
          Everything you keep. Nothing in your way.
        </h2>
      </BlurFade>

      {/* Spotify-clean: bare large green icons, zero rounded boxes */}
      <div className="grid grid-cols-1 gap-10 sm:grid-cols-2 lg:grid-cols-4 lg:gap-9">
        {CAPABILITIES.map((cap, idx) => {
          const Icon = CAP_ICONS[cap.id];
          return (
            <BlurFade key={cap.id} delay={idx * 0.06} yOffset={16}>
              <article className="flex flex-col items-start gap-3.5">
                <Icon size={30} strokeWidth={2} className="text-[#1ed760]" aria-hidden="true" />
                <h3 className="text-[20px] font-bold leading-[1.2] tracking-[-0.02em] text-[#f8f7fc]">
                  {cap.title}
                </h3>
                <p className="text-[15px] leading-[1.55] text-[#a7a3b8]">
                  {cap.description}
                </p>
              </article>
            </BlurFade>
          );
        })}
      </div>
    </section>
  );
}
