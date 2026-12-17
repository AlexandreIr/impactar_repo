import { GearPattern } from "@/components/brand/gear-pattern";
import { Logo } from "@/components/brand/logo";

/** Fundo ocre com engrenagens + logo, usado nas telas fora da área logada (login, senha). */
export function AuthShell({ children }: { children: React.ReactNode }) {
  return (
    <main
      data-page="ochre"
      className="relative flex grow flex-col items-center justify-center gap-6 overflow-hidden bg-ochre px-4 py-10"
    >
      <GearPattern />
      <Logo tone="light" size="lg" className="relative" />
      <div className="relative w-full max-w-sm">{children}</div>
    </main>
  );
}
