import { Ban, BarChart2, DownloadCloud, Shuffle } from 'lucide-react';
import { CAPABILITIES } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { Icon3D, type Icon3DName } from './ui/Icon3D';
import { MaskReveal } from './ui/MaskReveal';
import { SpotlightCard } from './ui/SpotlightCard';
import { CadenceLogo } from './CadenceLogo';

const CAP_META: Record<
  (typeof CAPABILITIES)[number]['id'],
  { icon3d: Icon3DName; fallback: typeof Ban }
> = {
  'ad-free': { icon3d: 'adfree', fallback: Ban },
  bitrate: { icon3d: 'bitrate', fallback: BarChart2 },
  offline: { icon3d: 'offline', fallback: DownloadCloud },
  control: { icon3d: 'queue', fallback: Shuffle },
};

export function CapabilitiesAndOrb() {
  return (
    <section id="capabilities" className="scroll-mt-24 mx-auto max-w-[1160px] px-5 pt-14 pb-12 sm:px-6 sm:pt-18 sm:pb-14">
      <div className="mx-auto mb-10 flex max-w-[680px] flex-col items-center text-center">
        <BlurFade className="mb-3 inline-flex items-center gap-2 text-[14px] font-semibold text-[#c084fc]">
          <CadenceLogo size={20} />
          <span>Why Cadence</span>
        </BlurFade>
        <h2 className="text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[
              { text: 'All the essentials.' },
              { text: 'None of the noise.', accent: true },
            ]}
          />
        </h2>
      </div>

      <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
        {CAPABILITIES.map((cap, idx) => {
          const meta = CAP_META[cap.id];
          return (
            <BlurFade key={cap.id} delay={idx * 0.06} yOffset={16}>
              <SpotlightCard className="group flex h-full flex-col items-start gap-4 rounded-[24px] border border-[rgba(196,181,253,0.12)] bg-[#111018]/72 p-6 transition-colors duration-200 hover:border-[rgba(192,132,252,0.32)]">
                <Icon3D name={meta.icon3d} fallback={meta.fallback} size={74} />
                <div>
                  <h3 className="text-[20px] font-bold leading-[1.2] tracking-[-0.02em] text-[#ffffff] transition-colors group-hover:text-[#1ed760]">
                    {cap.title}
                  </h3>
                  <p className="mt-2 text-[15px] leading-[1.55] text-[#b3b3b3]">
                    {cap.description}
                  </p>
                </div>
              </SpotlightCard>
            </BlurFade>
          );
        })}
      </div>
    </section>
  );
}
