"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

import { cn } from "@/lib/utils";

const TABS = [
  { href: "/cursos", label: "Cursos", activeFor: ["/cursos", "/trilhas"] },
  { href: "/anotacoes", label: "Anotações", activeFor: ["/anotacoes"] },
  { href: "/certificados", label: "Certificados", activeFor: ["/certificados"] },
];

/** Abas da área do aluno (S5-01): substituem os itens Anotações e Certificados do cabeçalho. */
export function StudentAreaTabs() {
  const pathname = usePathname();

  return (
    <nav aria-label="Área do aluno" className="border-b">
      <ul className="-mb-px flex gap-1">
        {TABS.map((tab) => {
          const active = tab.activeFor.some((path) => pathname.startsWith(path));
          return (
            <li key={tab.href}>
              <Link
                href={tab.href}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "inline-flex min-h-11 items-center border-b-2 px-3 text-sm text-muted-foreground transition-colors outline-none hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring md:min-h-10",
                  active ? "border-primary font-medium text-primary" : "border-transparent",
                )}
              >
                {tab.label}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
