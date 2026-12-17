import Link from "next/link";

import { Logo } from "@/components/brand/logo";

/** Cabeçalho das páginas públicas (sem consulta de sessão). */
export function PublicHeader() {
  return (
    <header data-page="narrow" className="border-b bg-card">
      <div className="mx-auto flex max-w-3xl items-center justify-between px-4 py-3">
        <Link href="/validar" aria-label="Validar certificado">
          <Logo size="sm" />
        </Link>
        <Link href="/login" className="flex min-h-10 items-center px-2 text-sm text-muted-foreground hover:text-foreground">
          Entrar
        </Link>
      </div>
    </header>
  );
}
