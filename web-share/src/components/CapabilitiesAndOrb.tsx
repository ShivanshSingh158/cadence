import { Ban, BarChart2, DownloadCloud, Shuffle } from 'lucide-react';
import { CAPABILITIES } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { Icon3D, type Icon3DName } from './ui/Icon3D';
import { MaskReveal } from './ui/MaskReveal';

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
      <div className="mx-auto mb-12 flex max-w-[680px] flex-col items-center text-center">
        <h2 className="text-[clamp(30px,4.8vw,48px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[{ text: 'Essentials without interruptions' }]}
          />
        </h2>
      </div>

      {/* Flat hairline-divided capability grid (zero boxed card soup) */}
      <div className="grid grid-cols-1 divide-y divide-[rgba(196,181,253,0.12)] border-y border-[rgba(196,181,253,0.12)] sm:grid-cols-2 sm:divide-y-0 lg:grid-cols-4 lg:divide-x">
        {CAPABILITIES.map((cap, idx) => {
          const meta = CAP_META[cap.id];
          return (
            <BlurFade key={cap.id} delay={idx * 0.05} yOffset={12}>
              <div className="group flex h-full flex-col items-start gap-4 px-2 py-8 sm:px-6 lg:py-9">
                <Icon3D name={meta.icon3d} fallback={meta.fallback} size={64} />
                <div>
                  <h3 className="text-[19px] font-bold leading-[1.22] tracking-[-0.02em] text-[#ffffff] transition-colors group-hover:text-[#1ed760]">
                    {cap.title}
                  </h3>
                  <p className="mt-2 text-[15px] leading-[1.55] text-[#b3b3b3]">
                    {cap.description}
                  </p>
                </div>
              </div>
            </BlurFade>
          );
        })}
      </div>
    </section>
  );
}
