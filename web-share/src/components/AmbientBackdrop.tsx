/**
 * Lightweight static obsidian canvas tone — zero expensive 124px blur layers.
 */
export function AmbientBackdrop() {
  return (
    <div
      aria-hidden="true"
      className="pointer-events-none fixed inset-0 -z-10"
      style={{
        background:
          'radial-gradient(ellipse 68% 48% at 18% 0%, rgba(168,85,247,0.08), transparent 72%), radial-gradient(ellipse 56% 40% at 88% 100%, rgba(30,215,96,0.045), transparent 72%), #09080e',
      }}
    />
  );
}
