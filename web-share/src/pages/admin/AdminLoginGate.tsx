import { useState, type FormEvent } from 'react';
import { motion, useReducedMotion } from 'motion/react';
import {
  ArrowLeft,
  ArrowRight,
  ClipboardPaste,
  Eye,
  EyeOff,
  Loader2,
  ShieldCheck,
} from 'lucide-react';
import { CadenceLogo } from '../../components/CadenceLogo';
import { BorderBeam } from '../../components/ui/BorderBeam';
import { MagneticButton } from '../../components/ui/MagneticButton';
import { MaskReveal } from '../../components/ui/MaskReveal';
import { BlurFade } from '../../components/ui/BlurFade';

interface AdminLoginGateProps {
  loading: boolean;
  error: string;
  shakeKey: number;
  onSubmit: (token: string, remember: boolean) => void;
  onBackHome: () => void;
}

export function AdminLoginGate({
  loading,
  error,
  shakeKey,
  onSubmit,
  onBackHome,
}: AdminLoginGateProps) {
  const prefersReduced = useReducedMotion();
  const [token, setToken] = useState('');
  const [showToken, setShowToken] = useState(false);
  const [remember, setRemember] = useState(false);
  const [pasteHint, setPasteHint] = useState(false);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!token.trim() || loading) return;
    onSubmit(token.trim(), remember);
  };

  const handlePaste = async () => {
    if (!navigator.clipboard) return;
    try {
      const text = (await navigator.clipboard.readText()).trim();
      if (text) {
        setToken(text);
        setPasteHint(true);
        window.setTimeout(() => setPasteHint(false), 1400);
      }
    } catch {
      // Clipboard permission denied — ignore quietly
    }
  };

  return (
    <div className="relative flex min-h-[100svh] flex-col items-center justify-center overflow-hidden px-5 py-16">
      {/* Soft animated studio rings behind login card */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 overflow-hidden"
      >
        <motion.div
          animate={prefersReduced ? undefined : { scale: [1, 1.06, 1], opacity: [0.35, 0.5, 0.35] }}
          transition={{ duration: 9, repeat: Infinity, ease: 'easeInOut' }}
          className="absolute top-1/2 left-1/2 h-[540px] w-[540px] -translate-x-1/2 -translate-y-1/2 rounded-full border border-[rgba(168,85,247,0.16)]"
        />
        <motion.div
          animate={prefersReduced ? undefined : { scale: [1, 1.09, 1], opacity: [0.22, 0.36, 0.22] }}
          transition={{ duration: 12, repeat: Infinity, ease: 'easeInOut', delay: 1 }}
          className="absolute top-1/2 left-1/2 h-[780px] w-[780px] -translate-x-1/2 -translate-y-1/2 rounded-full border border-[rgba(30,215,96,0.09)]"
        />
      </div>

      {/* Back to website button */}
      <button
        type="button"
        onClick={onBackHome}
        className="fixed top-5 left-5 z-20 inline-flex min-h-[40px] items-center gap-2 rounded-full border border-[rgba(196,181,253,0.14)] bg-[#111018]/80 px-4 text-[13.5px] font-semibold text-[#cfc8e0] backdrop-blur-xl transition-colors hover:border-[rgba(192,132,252,0.34)] hover:text-white"
      >
        <ArrowLeft size={15} strokeWidth={2} aria-hidden="true" />
        <span>Website</span>
      </button>

      <div className="relative z-10 w-full max-w-[448px]">
        {/* Brand emblem + headline */}
        <div className="mb-8 flex flex-col items-center text-center">
          <motion.div
            animate={prefersReduced ? undefined : { y: [0, -6, 0] }}
            transition={{ duration: 4.5, repeat: Infinity, ease: 'easeInOut' }}
            className="mb-5 flex h-[68px] w-[68px] items-center justify-center rounded-2xl border border-[rgba(192,132,252,0.22)] bg-[#171521]/90 shadow-[0_18px_48px_rgba(168,85,247,0.28)]"
          >
            <CadenceLogo size={38} variant="rim" />
          </motion.div>

          <BlurFade delay={0.04}>
            <div className="mb-2.5 inline-flex items-center gap-2 rounded-full border border-[rgba(192,132,252,0.22)] bg-[rgba(168,85,247,0.1)] px-3.5 py-1 text-[12px] font-semibold text-[#d8b4fe]">
              <span className="live-pulse h-1.5 w-1.5 rounded-full bg-[#1ed760]" />
              <span>Admin Studio</span>
            </div>
          </BlurFade>

          <h1 className="text-[clamp(30px,5vw,40px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
            <MaskReveal
              lines={[
                { text: 'Cadence Admin' },
                { text: 'Clear view of your app.', accent: true },
              ]}
            />
          </h1>

          <BlurFade delay={0.14}>
            <p className="mt-3 max-w-[360px] text-[15px] leading-[1.55] text-[#b3b3b3]">
              See crashes, real error reports, and live app health in one quiet place.
            </p>
          </BlurFade>
        </div>

        {/* Glass sign-in card with traveling BorderBeam + shake on wrong passkey */}
        <motion.div
          key={shakeKey}
          initial={shakeKey > 0 && !prefersReduced ? { x: 0 } : false}
          animate={
            shakeKey > 0 && !prefersReduced
              ? { x: [0, -10, 10, -7, 7, -3, 3, 0] }
              : { x: 0 }
          }
          transition={{ duration: 0.42, ease: [0.22, 1, 0.36, 1] }}
        >
          <div className="film-grain relative overflow-hidden rounded-[22px] border border-[rgba(196,181,253,0.14)] bg-[#111018]/92 p-6 shadow-[0_30px_90px_rgba(0,0,0,0.68)] backdrop-blur-2xl sm:p-7">
            <BorderBeam durationSeconds={8} />

            <form onSubmit={handleSubmit} className="relative z-10 space-y-4">
              <div>
                <label
                  htmlFor="admin-passkey"
                  className="mb-2 block text-[13.5px] font-semibold text-[#e7e4f0]"
                >
                  Admin passkey
                </label>
                <div className="relative flex items-center">
                  <input
                    id="admin-passkey"
                    type={showToken ? 'text' : 'password'}
                    value={token}
                    onChange={(e) => setToken(e.target.value)}
                    placeholder="Paste your passkey here"
                    autoComplete="off"
                    spellCheck={false}
                    className="font-mono-code min-h-[48px] w-full rounded-xl border border-[rgba(196,181,253,0.16)] bg-[#09080e]/90 py-2.5 pr-22 pl-3.5 text-[13.5px] text-[#ffffff] placeholder-[#716b82] transition-colors focus:border-[rgba(30,215,96,0.58)]"
                  />
                  <div className="absolute right-2 flex items-center gap-1">
                    <button
                      type="button"
                      onClick={handlePaste}
                      title="Paste from clipboard"
                      aria-label="Paste passkey from clipboard"
                      className={`inline-flex h-8 w-8 items-center justify-center rounded-lg transition-colors ${
                        pasteHint
                          ? 'bg-[rgba(30,215,96,0.18)] text-[#1ed760]'
                          : 'text-[#9ca3af] hover:bg-white/10 hover:text-white'
                      }`}
                    >
                      <ClipboardPaste size={15} strokeWidth={2} aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      onClick={() => setShowToken((v) => !v)}
                      title={showToken ? 'Hide passkey' : 'Show passkey'}
                      aria-label={showToken ? 'Hide passkey' : 'Show passkey'}
                      className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-[#9ca3af] transition-colors hover:bg-white/10 hover:text-white"
                    >
                      {showToken ? (
                        <EyeOff size={15} strokeWidth={2} aria-hidden="true" />
                      ) : (
                        <Eye size={15} strokeWidth={2} aria-hidden="true" />
                      )}
                    </button>
                  </div>
                </div>
              </div>

              <label className="flex cursor-pointer items-center gap-2.5 text-[13px] text-[#b3b3b3] select-none">
                <input
                  type="checkbox"
                  checked={remember}
                  onChange={(e) => setRemember(e.target.checked)}
                  className="h-4 w-4 rounded border-[rgba(196,181,253,0.28)] bg-[#09080e] accent-[#1ed760]"
                />
                <span>Stay signed in on this browser</span>
              </label>

              {error && (
                <motion.p
                  initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -4 }}
                  animate={{ opacity: 1, y: 0 }}
                  role="alert"
                  className="rounded-xl border border-[rgba(255,92,108,0.28)] bg-[rgba(255,92,108,0.1)] px-3.5 py-2.5 text-[13px] font-medium text-[#ff9aa4]"
                >
                  {error}
                </motion.p>
              )}

              <div className="pt-1">
                <MagneticButton className="w-full" strength={4}>
                  <button
                    type="submit"
                    disabled={loading || !token.trim()}
                    className="sheen-pill inline-flex min-h-[48px] w-full items-center justify-center gap-2 rounded-full bg-[#1ed760] px-6 text-[15px] font-bold text-[#051109] shadow-[0_14px_34px_rgba(30,215,96,0.28)] transition-all hover:brightness-105 active:scale-[0.985] disabled:cursor-not-allowed disabled:opacity-55"
                  >
                    {loading ? (
                      <>
                        <Loader2 size={17} className="animate-spin" aria-hidden="true" />
                        <span>Checking passkey…</span>
                      </>
                    ) : (
                      <>
                        <span>Open dashboard</span>
                        <ArrowRight size={17} strokeWidth={2.4} aria-hidden="true" />
                      </>
                    )}
                  </button>
                </MagneticButton>
              </div>
            </form>

            <div className="relative z-10 mt-5 flex items-center justify-center gap-2 border-t border-[rgba(196,181,253,0.08)] pt-4 text-[12px] text-[#9b94ab]">
              <ShieldCheck size={14} className="shrink-0 text-[#c084fc]" aria-hidden="true" />
              <span>
                Passkey stays in this browser {remember ? '(saved locally)' : '(tab session only)'}.
              </span>
            </div>
          </div>
        </motion.div>
      </div>
    </div>
  );
}
