import { Component, type ErrorInfo, type ReactNode } from 'react';

interface ErrorBoundaryProps {
  children: ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
}

export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { hasError: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('Cadence UI error boundary caught:', error, info.componentStack);
  }

  render() {
    if (!this.state.hasError) {
      return this.props.children;
    }

    return (
      <div className="flex min-h-[100svh] flex-col items-center justify-center bg-[#09080e] px-6 text-center text-white">
        <p className="text-[13px] font-semibold text-[#c084fc]">Cadence Music</p>
        <h1 className="mt-2 text-[clamp(28px,5vw,42px)] font-extrabold tracking-[-0.03em]">
          Something went off-beat.
        </h1>
        <p className="mt-3 max-w-[420px] text-[15px] leading-[1.55] text-[#b3b3b3]">
          Reload the page to jump back in, or grab the Android app directly below.
        </p>
        <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
          <button
            type="button"
            onClick={() => window.location.reload()}
            className="inline-flex min-h-[46px] items-center rounded-full bg-[#1ed760] px-6 text-[14.5px] font-bold text-black transition-transform hover:brightness-105 active:scale-[0.98]"
          >
            Reload page
          </button>
          <a
            href="/download?direct=1"
            className="inline-flex min-h-[46px] items-center rounded-full border border-white/20 px-6 text-[14.5px] font-semibold text-white transition-colors hover:bg-white/10"
          >
            Download APK
          </a>
        </div>
      </div>
    );
  }
}
