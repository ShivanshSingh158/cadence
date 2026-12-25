import { useState } from 'react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { MARQUEE_SLOTS, type MarqueeSlot } from '../data/siteContent';
import { PhoneMiniScreen } from './PhoneMiniScreens';
import { BlurFade } from './ui/BlurFade';

function PhoneSlotFrame({ slot, isClone }: { slot: MarqueeSlot; isClone?: boolean }) {
  const [ext, setExt] = useState<'webp' | 'png' | 'fallback'>('webp');

  const baseName = slot.filename.replace(/\.webp$/, '');
  const src = ext === 'webp' ? `/screenshots/${baseName}.webp` : `/screenshots/${baseName}.png`;

  return (
    <figure className="group flex shrink-0 flex-col items-center gap-4 px-2 py-4">
      <div
        className="relative h-[396px] w-[196px] overflow-hidden rounded-[30px] border border-[rgba(196,181,253,0.2)] bg-[#171521] p-[8px] transition-transform duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] group-hover:-translate-y-2.5 group-hover:scale-[1.04] group-hover:rotate-0 sm:h-[440px] sm:w-[216px] sm:rounded-[34px] sm:p-[9px]"
        style={{
          transform: `rotate(${slot.tiltDeg}deg)`,
          boxShadow: 'var(--shadow-neutral)',
        }}
      >
        <div className="relative h-full w-full overflow-hidden rounded-[26px] bg-[#07060b]">
          {/* Subtle top speaker notch */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute left-1/2 top-2.5 z-20 h-3 w-12 -translate-x-1/2 rounded-full bg-black/85"
          />

          {ext !== 'fallback' ? (
            <img
              src={src}
              alt={isClone ? '' : `${slot.title} screen preview in Cadence Music`}
              loading="lazy"
              draggable={false}
              onError={() => setExt((prev) => (prev === 'webp' ? 'png' : 'fallback'))}
              className="h-full w-full object-cover"
            />
          ) : (
            <PhoneMiniScreen id={slot.id} />
          )}
        </div>
      </div>

      <figcaption className="max-w-[200px] text-center">
        <div className="text-[14px] font-semibold text-[#f8f7fc] transition-colors group-hover:text-[#1ed760]">
          {slot.title}
        </div>
        <div className="mt-0.5 text-[12px] leading-[1.4] text-[#a7a3b8]">
          {slot.caption}
        </div>
      </figcaption>
    </figure>
  );
}

export function PhoneMarquee() {
  const { isPlaying } = useMotionPlayback();
  const [pointerPaused, setPointerPaused] = useState(false);
  const paused = pointerPaused || !isPlaying;

  return (
    <section id="showcase" className="overflow-x-clip py-20">
      <BlurFade className="mx-auto mb-12 max-w-[680px] px-5 text-center sm:px-6">
        <p className="text-[13px] font-semibold text-[#c084fc]">See it in action</p>
        <h2 className="mt-2.5 text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#f8f7fc]">
          Built for the way you actually listen
        </h2>
        <p className="mt-3.5 text-[16px] leading-[1.55] text-[#a7a3b8]">
          Hover, focus, or press and hold any screen to pause the glide and inspect it up close.
        </p>
      </BlurFade>

      <div
        className="marquee-viewport mx-auto w-full select-none py-6"
        data-paused={paused ? 'true' : 'false'}
        onPointerDown={() => setPointerPaused(true)}
        onPointerUp={() => setPointerPaused(false)}
        onPointerLeave={() => setPointerPaused(false)}
        onPointerCancel={() => setPointerPaused(false)}
      >
        <div className="marquee-track">
          <div className="flex items-start gap-6 pr-6">
            {MARQUEE_SLOTS.map((slot) => (
              <PhoneSlotFrame key={slot.id} slot={slot} />
            ))}
          </div>

          <div
            className="marquee-clone flex items-start gap-6 pr-6"
            aria-hidden="true"
            inert
          >
            {MARQUEE_SLOTS.map((slot) => (
              <PhoneSlotFrame key={`clone-${slot.id}`} slot={slot} isClone />
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
