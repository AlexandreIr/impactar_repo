import Link from "next/link";

import { TERMS_PATH } from "@/lib/auth";

/** Rodapé global. /termos exige login (o proxy leva ao login e volta para cá). */
export function SiteFooter() {
  return (
    <footer className="border-t bg-background">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-2 px-4 py-4 text-xs text-muted-foreground">
        <span>impactar · Formação docente</span>
        <Link href={TERMS_PATH} className="hover:text-foreground hover:underline">
          Termo de uso e privacidade
        </Link>
      </div>
    </footer>
  );
}
