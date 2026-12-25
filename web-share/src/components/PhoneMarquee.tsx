import { useState } from 'react';
import { Image as ImageIcon } from 'lucide-react';
import { MARQUEE_SLOTS, type MarqueeSlot } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';

function PhoneSlotFrame({ slot, isClone }: { slot: MarqueeSlot; isClone?: boolean }) {
  // Checks /screenshots/<id>.webp -> /screenshots/<id>.png -> clean branded slot placeholder
  const [ext, setExt] = useState<'webp' | 'png' | 'fallback'>('webp');

  const baseName = slot.filename.replace(/\.webp$/, '');
  const src = ext === 'webp' ? `/screenshots/${baseName}.webp` : `/screenshots/${baseName}.png`;

  return (
    <figure className="group flex shrink-0 flex-col items-center gap-4 px-2 py-4">
      <div
        className="relative h-[440px] w-[216px] overflow-hidden rounded-[34px] border border-[rgba(196,181,253,0.18)] bg-[#171521] p-[9px] transition-transform duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] group-hover:-translate-y-2 group-hover:scale-[1.03] group-hover:rotate-0"
        style={{
          transform: `rotate(${slot.tiltDeg}deg)`,
          boxShadow: 'var(--shadow-neutral)',
        }}
      >
        <div className="relative h-full w-full overflow-hidden rounded-[26px] bg-[#07060b]">
          {/* Subtle top speaker notch */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute left-1/2 top-2.5 z-20 h-3 w-12 -translate-x-1/2 rounded-full bg-black/80"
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
            <div
              className="film-grain flex h-full w-full flex-col justify-between p-5 pt-9"
              style={{
                background: `radial-gradient(circle at 24% 18%, ${slot.accentFrom}38, transparent 58%), linear-gradient(180deg, #171521 0%, #07060b 100%)`,
              }}
            >
              <div className="relative z-10 flex items-center justify-between">
                <span className="rounded-full border border-[rgba(196,181,253,0.2)] bg-[#07060b]/60 px-2.5 py-1 text-[11px] font-semibold text-[#f8f7fc]">
                  {slot.title}
                </span>
              </div>

              <div className="relative z-10 flex flex-col items-center gap-3 text-center">
                <div
                  className="flex h-12 w-12 items-center justify-center rounded-2xl border border-[rgba(196,181,253,0.22)]"
                  style={{
                    background: `linear-gradient(135deg, ${slot.accentFrom}44, ${slot.accentTo}44)`,
                  }}
                >
                  <ImageIcon size={20} strokeWidth={1.75} className="text-[#f8f7fc]" aria-hidden="true" />
                </div>
                <div>
                  <p className="text-[13px] font-semibold text-[#f8f7fc]">Screenshot slot</p>
                  <p className="mt-1.5 text-[11px] leading-[1.45] text-[#a7a3b8]">
                    Drop into <code className="text-[#a7a3b8]">public/screenshots/</code>
                    <br />
                    <code className="mt-0.5 inline-block text-[11px] font-semibold text-[#c084fc]">
                      {slot.filename}
                    </code>
                  </p>
                </div>
              </div>

              <div className="relative z-10 rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#07060b]/65 px-3 py-2.5">
                <p className="text-[11px] font-medium leading-[1.35] text-[#a7a3b8]">
                  {slot.hint}
                </p>
              </div>
            </div>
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
  const [pointerPaused, setPointerPaused] = useState(false);

  return (
    <section id="showcase" className="overflow-x-clip py-20">
      <BlurFade className="mx-auto mb-12 max-w-[680px] px-6 text-center">
        <p className="text-[13px] font-semibold text-[#c084fc]">See it in action</p>
        <h2 className="mt-2.5 text-[clamp(28px,4.6vw,48px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#f8f7fc]">
          Built for the way you actually listen
        </h2>
        <p className="mt-3.5 text-[16px] leading-[1.55] text-[#a7a3b8]">
          Hover, focus, or press and hold any screen to pause the glide and inspect the layout up close.
        </p>
      </BlurFade>

      <div
        className="marquee-viewport mx-auto w-full select-none py-6"
        data-paused={pointerPaused ? 'true' : 'false'}
        onPointerDown={() => setPointerPaused(true)}
        onPointerUp={() => setPointerPaused(false)}
        onPointerLeave={() => setPointerPaused(false)}
        onPointerCancel={() => setPointerPaused(false)}
      >
        <div className="marquee-track">
          {/* Primary accessible track */}
          <div className="flex items-start gap-6 pr-6">
            {MARQUEE_SLOTS.map((slot) => (
              <PhoneSlotFrame key={slot.id} slot={slot} />
            ))}
          </div>

          {/* Seamless duplicate track marked aria-hidden + inert for single-pass Tab order */}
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
