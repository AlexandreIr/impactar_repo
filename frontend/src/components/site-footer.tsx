import Link from "next/link";

import { TERMS_PATH } from "@/lib/auth";

export function SiteFooter() {
  return (
    <footer className="border-t bg-card text-muted-foreground group-has-data-[page=ochre]/body:border-white/15 group-has-data-[page=ochre]/body:bg-ochre group-has-data-[page=ochre]/body:text-white/90">
      <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-x-4 px-4 py-3 text-xs group-has-data-[page=narrow]/body:max-w-3xl group-has-data-[page=wide]/body:max-w-7xl sm:flex-row">
        <span>Impactar · Formação docente</span>
        <div className="flex flex-col items-center gap-x-4 sm:flex-row">
          <Link
            href={TERMS_PATH}
            className="flex min-h-10 items-center hover:text-foreground hover:underline group-has-data-[page=ochre]/body:hover:text-white md:min-h-0"
          >
            Termo de uso e privacidade
          </Link>
          <Link
            href="/privacidade"
            className="flex min-h-10 items-center hover:text-foreground hover:underline group-has-data-[page=ochre]/body:hover:text-white md:min-h-0"
          >
            Política de privacidade
          </Link>
        </div>
      </div>
    </footer>
  );
}
