import { useState } from 'react';
import { motion, useScroll, useSpring, useTransform, useVelocity } from 'motion/react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { MARQUEE_SLOTS, type MarqueeSlot } from '../data/siteContent';
import { PhoneMiniScreen } from './PhoneMiniScreens';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';

function PhoneSlotFrame({ slot, isClone }: { slot: MarqueeSlot; isClone?: boolean }) {
  const [ext, setExt] = useState<'webp' | 'png' | 'fallback'>('webp');

  const baseName = slot.filename.replace(/\.webp$/, '');
  const src = ext === 'webp' ? `/screenshots/${baseName}.webp` : `/screenshots/${baseName}.png`;

  return (
    <figure className="group flex shrink-0 flex-col items-center gap-4 px-2 py-4">
      <div
        className="relative h-[396px] w-[196px] overflow-hidden rounded-[30px] border border-[rgba(255, 255, 255,0.22)] bg-[#171521] p-[8px] transition-[transform,border-color,box-shadow] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] group-hover:-translate-y-3 group-hover:scale-[1.045] group-hover:rotate-0 group-hover:border-[rgba(30, 215, 96,0.45)] group-hover:shadow-[0_28px_64px_rgba(29, 185, 84,0.3)] sm:h-[440px] sm:w-[216px] sm:rounded-[34px] sm:p-[9px]"
        style={{
          transform: `rotate(${slot.tiltDeg}deg)`,
          boxShadow: 'var(--shadow-neutral)',
        }}
      >
        <div className="relative h-full w-full overflow-hidden rounded-[26px] bg-[#09080e]">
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
        <div className="text-[14px] font-semibold text-[#ffffff] transition-colors group-hover:text-[#1ed760]">
          {slot.title}
        </div>
        <div className="mt-0.5 text-[12px] leading-[1.4] text-[#b3b3b3]">
          {slot.caption}
        </div>
      </figcaption>
    </figure>
  );
}

export function PhoneMarquee() {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const [pointerPaused, setPointerPaused] = useState(false);
  const paused = pointerPaused || !isPlaying;

  // Scroll-velocity lean & subtle lateral push for liquid momentum
  const { scrollY } = useScroll();
  const scrollVelocity = useVelocity(scrollY);
  const smoothVelocity = useSpring(scrollVelocity, { stiffness: 120, damping: 26, mass: 0.45 });
  const skewX = useTransform(smoothVelocity, [-1800, 1800], [-1.8, 1.8]);
  const driftX = useTransform(smoothVelocity, [-1800, 1800], [-28, 28]);

  return (
    <section id="showcase" className="overflow-x-clip py-14">
      <div className="mx-auto mb-12 max-w-[680px] px-5 text-center sm:px-6">
        <BlurFade>
          <p className="text-[13px] font-semibold text-[#c084fc]">See it in action</p>
        </BlurFade>
        <h2 className="mt-2.5 text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[
              { text: 'Built for the way' },
              { text: 'you actually listen', accent: true },
            ]}
          />
        </h2>
        <BlurFade delay={0.08}>
          <p className="mt-3.5 text-[16px] leading-[1.55] text-[#b3b3b3]">
            Hover, focus, or press and hold any screen to pause the glide and inspect it up close.
          </p>
        </BlurFade>
      </div>

      <motion.div
        style={prefersReduced ? undefined : { skewX, x: driftX }}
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
      </motion.div>
    </section>
  );
}
