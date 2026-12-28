import { motion, useReducedMotion } from 'motion/react';
import {
  Activity,
  BarChart3,
  Bug,
  LogOut,
  RefreshCw,
  ScrollText,
} from 'lucide-react';
import { CadenceLogo } from '../../components/CadenceLogo';
import type { AdminTab } from './adminTypes';

interface AdminTopBarProps {
  activeTab: AdminTab;
  openCount: number;
  loading: boolean;
  autoRefresh: boolean;
  onTabChange: (tab: AdminTab) => void;
  onToggleAutoRefresh: () => void;
  onRefresh: () => void;
  onSignOut: () => void;
  onGoHome: () => void;
}

const TABS: { id: AdminTab; label: string; icon: typeof Bug }[] = [
  { id: 'issues', label: 'Issues', icon: Bug },
  { id: 'insights', label: 'Insights', icon: BarChart3 },
  { id: 'status', label: 'App Status', icon: Activity },
  { id: 'audit', label: 'Audit Log', icon: ScrollText },
];

export function AdminTopBar({
  activeTab,
  openCount,
  loading,
  autoRefresh,
  onTabChange,
  onToggleAutoRefresh,
  onRefresh,
  onSignOut,
  onGoHome,
}: AdminTopBarProps) {
  const prefersReduced = useReducedMotion();

  return (
    <header className="sticky top-0 z-40 border-b border-[rgba(196,181,253,0.12)] bg-[#09080e]/95 backdrop-blur-md">
      <div className="mx-auto flex max-w-[1600px] flex-wrap items-center justify-between gap-2 px-4 py-2 sm:px-5">
        {/* Brand */}
        <button
          type="button"
          onClick={onGoHome}
          className="group flex items-center gap-2.5 text-left"
          title="Back to Cadence website"
        >
          <span className="flex h-9 w-9 items-center justify-center rounded-xl border border-[rgba(192,132,252,0.2)] bg-[#171521] transition-colors group-hover:border-[rgba(30,215,96,0.4)]">
            <CadenceLogo size={22} variant="rim" />
          </span>
          <span className="leading-tight">
            <span className="block text-[15px] font-extrabold tracking-[-0.02em] text-white">
              Cadence Admin
            </span>
            <span className="block text-[11.5px] font-medium text-[#9b94ab]">
              Live bug reports
            </span>
          </span>
        </button>

        {/* Tabs — Desktop center */}
        <nav
          aria-label="Admin sections"
          className="order-3 flex w-full items-center gap-1 rounded-full border border-[rgba(196,181,253,0.11)] bg-[#111018] p-1 md:order-2 md:w-auto"
        >
          {TABS.map((tab) => {
            const active = activeTab === tab.id;
            const Icon = tab.icon;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => onTabChange(tab.id)}
                className={`relative flex flex-1 items-center justify-center gap-1.5 rounded-full px-3.5 py-2 text-[13px] font-semibold transition-colors md:flex-none ${
                  active ? 'text-[#051109]' : 'text-[#b3b3b3] hover:text-white'
                }`}
              >
                {active && (
                  <motion.span
                    layoutId="admin-top-tab-pill"
                    transition={
                      prefersReduced
                        ? { duration: 0 }
                        : { type: 'spring', stiffness: 420, damping: 34 }
                    }
                    className="absolute inset-0 rounded-full bg-[#ffffff]"
                  />
                )}
                <span className="relative z-10 flex items-center gap-1.5">
                  <Icon size={14} strokeWidth={2.2} aria-hidden="true" />
                  <span>{tab.label}</span>
                  {tab.id === 'issues' && openCount > 0 && (
                    <span
                      className={`font-mono-code rounded-full px-1.5 py-0.2 text-[11px] font-bold ${
                        active
                          ? 'bg-[#09080e] text-[#1ed760]'
                          : 'bg-[rgba(192,132,252,0.18)] text-[#e9d5ff]'
                      }`}
                    >
                      {openCount}
                    </span>
                  )}
                </span>
              </button>
            );
          })}
        </nav>

        {/* Actions */}
        <div className="order-2 flex items-center gap-2 md:order-3">
          <button
            type="button"
            onClick={onToggleAutoRefresh}
            title="Toggle automatic refresh every 30 seconds"
            className={`inline-flex min-h-[34px] items-center gap-1.5 rounded-full border px-2.5 text-[12px] font-semibold transition-colors ${
              autoRefresh
                ? 'border-[rgba(30,215,96,0.38)] bg-[rgba(30,215,96,0.1)] text-[#1ed760]'
                : 'border-[rgba(196,181,253,0.14)] bg-[#111018] text-[#9ca3af] hover:text-white'
            }`}
          >
            <span
              className={`h-1.5 w-1.5 rounded-full ${
                autoRefresh ? 'live-pulse bg-[#1ed760]' : 'bg-[#6b7280]'
              }`}
            />
            <span className="hidden sm:inline">{autoRefresh ? 'Live · 30s' : 'Paused'}</span>
          </button>

          <button
            type="button"
            onClick={onRefresh}
            disabled={loading}
            title="Refresh (R)"
            aria-label="Refresh reports"
            className="inline-flex h-[34px] w-[34px] items-center justify-center rounded-full border border-[rgba(196,181,253,0.14)] bg-[#111018] text-[#d4d0e0] transition-colors hover:border-[rgba(192,132,252,0.36)] hover:text-white disabled:opacity-60"
          >
            <RefreshCw
              size={14}
              strokeWidth={2.2}
              className={loading ? 'animate-spin text-[#1ed760]' : ''}
              aria-hidden="true"
            />
          </button>

          <button
            type="button"
            onClick={onSignOut}
            title="Sign out"
            className="inline-flex min-h-[34px] items-center gap-1.5 rounded-full border border-[rgba(196,181,253,0.14)] bg-[#111018] px-3 text-[12px] font-semibold text-[#d4d0e0] transition-colors hover:border-[rgba(255,92,108,0.35)] hover:text-[#ff9aa4]"
          >
            <LogOut size={13} strokeWidth={2.1} aria-hidden="true" />
            <span className="hidden sm:inline">Sign out</span>
          </button>
        </div>
      </div>
    </header>
  );
}
