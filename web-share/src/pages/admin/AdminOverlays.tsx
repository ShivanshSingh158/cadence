import { useEffect, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import { AlertTriangle, CheckCircle2, Info, Trash2, X } from 'lucide-react';
import type { AdminToast } from './adminTypes';

interface DeleteConfirmModalProps {
  open: boolean;
  heading?: string;
  title: string;
  description?: string;
  confirmLabel?: string;
  requireTypedConfirm?: string;
  deleting: boolean;
  onCancel: () => void;
  onConfirm: () => void;
}

export function DeleteConfirmModal({
  open,
  heading = 'Delete this bug report?',
  title,
  description,
  confirmLabel = 'Yes, delete',
  requireTypedConfirm,
  deleting,
  onCancel,
  onConfirm,
}: DeleteConfirmModalProps) {
  const prefersReduced = useReducedMotion();
  const [typed, setTyped] = useState('');

  useEffect(() => {
    if (open) setTyped('');
  }, [open]);

  const confirmBlocked =
    Boolean(requireTypedConfirm) && typed.trim() !== requireTypedConfirm;

  return (
    <AnimatePresence>
      {open && (
        <div
          className="fixed inset-0 z-[260] flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="delete-modal-title"
        >
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: prefersReduced ? 0 : 0.18 }}
            onClick={deleting ? undefined : onCancel}
            className="absolute inset-0 bg-[#050408]/78 backdrop-blur-md"
          />
          <motion.div
            initial={prefersReduced ? { opacity: 1 } : { opacity: 0, scale: 0.94, y: 12 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={prefersReduced ? { opacity: 0 } : { opacity: 0, scale: 0.95, y: 8 }}
            transition={
              prefersReduced
                ? { duration: 0 }
                : { type: 'spring', stiffness: 360, damping: 28 }
            }
            className="relative z-10 w-full max-w-[440px] rounded-2xl border border-[rgba(255,92,108,0.3)] bg-[#111018] p-6 shadow-[0_28px_72px_rgba(0,0,0,0.68)]"
          >
            <div className="flex items-start gap-3.5">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-[rgba(255,92,108,0.14)] text-[#ff5c6c]">
                <AlertTriangle size={22} strokeWidth={2} aria-hidden="true" />
              </div>
              <div className="min-w-0 flex-1">
                <h3
                  id="delete-modal-title"
                  className="text-[18px] font-bold tracking-[-0.02em] text-[#ffffff]"
                >
                  {heading}
                </h3>
                <p className="mt-1.5 text-[14px] leading-[1.5] text-[#b3b3b3]">
                  {description ? (
                    description
                  ) : (
                    <>
                      This permanently removes{' '}
                      <span className="font-semibold text-[#ffffff]">{title}</span> and all saved
                      phone samples from your database.
                    </>
                  )}
                </p>
              </div>
            </div>

            {requireTypedConfirm && (
              <div className="mt-4">
                <label
                  htmlFor="typed-delete-confirm"
                  className="block text-[12.5px] font-semibold text-[#e5e2ee]"
                >
                  Type <code className="font-mono-code text-[#ff9aa4]">{requireTypedConfirm}</code> to confirm
                </label>
                <input
                  id="typed-delete-confirm"
                  type="text"
                  autoFocus
                  value={typed}
                  onChange={(e) => setTyped(e.target.value)}
                  placeholder={requireTypedConfirm}
                  className="font-mono-code mt-2 min-h-[40px] w-full rounded-xl border border-[rgba(255,92,108,0.32)] bg-[#09080e] px-3 text-[13.5px] text-white placeholder-[#6b657a] focus:border-[#ff5c6c]"
                />
              </div>
            )}

            <div className="mt-6 flex items-center justify-end gap-2.5">
              <button
                type="button"
                disabled={deleting}
                onClick={onCancel}
                className="min-h-[40px] rounded-full border border-[rgba(196,181,253,0.16)] bg-[#171521] px-4 text-[13.5px] font-semibold text-[#e5e2ee] transition-colors hover:bg-[#221f30] disabled:opacity-50"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={deleting || confirmBlocked}
                onClick={onConfirm}
                className="inline-flex min-h-[40px] items-center gap-1.5 rounded-full bg-[#ff5c6c] px-4 text-[13.5px] font-bold text-[#140407] transition-transform hover:brightness-110 active:scale-[0.97] disabled:cursor-not-allowed disabled:opacity-45"
              >
                <Trash2 size={14} strokeWidth={2.2} aria-hidden="true" />
                <span>{deleting ? 'Clearing…' : confirmLabel}</span>
              </button>
            </div>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
}

interface ToastStackProps {
  toasts: AdminToast[];
  onDismiss: (id: number) => void;
}

export function AdminToastStack({ toasts, onDismiss }: ToastStackProps) {
  const prefersReduced = useReducedMotion();

  return (
    <div
      className="pointer-events-none fixed right-4 bottom-4 z-[280] flex w-[min(340px,calc(100vw-32px))] flex-col gap-2"
      aria-live="polite"
    >
      <AnimatePresence initial={false}>
        {toasts.map((toast) => {
          const icon =
            toast.tone === 'success' ? (
              <CheckCircle2 size={16} className="shrink-0 text-[#1ed760]" aria-hidden="true" />
            ) : toast.tone === 'error' ? (
              <AlertTriangle size={16} className="shrink-0 text-[#ff5c6c]" aria-hidden="true" />
            ) : (
              <Info size={16} className="shrink-0 text-[#c084fc]" aria-hidden="true" />
            );
          const borderColor =
            toast.tone === 'success'
              ? 'border-[rgba(30,215,96,0.34)]'
              : toast.tone === 'error'
              ? 'border-[rgba(255,92,108,0.36)]'
              : 'border-[rgba(192,132,252,0.32)]';

          return (
            <motion.div
              key={toast.id}
              layout
              initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 16, scale: 0.96 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: 8, scale: 0.96 }}
              transition={
                prefersReduced
                  ? { duration: 0 }
                  : { type: 'spring', stiffness: 380, damping: 28 }
              }
              className={`pointer-events-auto flex items-center gap-2.5 rounded-xl border ${borderColor} bg-[#171521] px-3.5 py-2.5 text-[13.5px] font-medium text-[#ffffff] shadow-[0_18px_40px_rgba(0,0,0,0.55)]`}
            >
              {icon}
              <span className="min-w-0 flex-1">{toast.message}</span>
              <button
                type="button"
                onClick={() => onDismiss(toast.id)}
                aria-label="Dismiss notification"
                className="rounded-full p-1 text-[#9ca3af] transition-colors hover:bg-white/10 hover:text-white"
              >
                <X size={13} aria-hidden="true" />
              </button>
            </motion.div>
          );
        })}
      </AnimatePresence>
    </div>
  );
}
