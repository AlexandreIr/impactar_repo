import type { ReactNode } from "react";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";

/** "← Voltar" no topo das páginas internas, com área de toque de 40 px no celular. */
export function BackLink({ href, children }: { href: string; children: ReactNode }) {
  return (
    <Link
      href={href}
      className="inline-flex min-h-10 items-center gap-1 text-sm text-muted-foreground hover:text-foreground md:min-h-0"
    >
      <ArrowLeft className="size-4 shrink-0" /> <span className="wrap-anywhere">{children}</span>
    </Link>
  );
}
