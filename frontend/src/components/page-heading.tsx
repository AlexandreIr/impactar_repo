import { cn } from "@/lib/utils";

interface PageHeadingProps {
  children: React.ReactNode;
  className?: string;
}

/**
 * Título principal da tela (S5-03, WCAG 1.3.1 / 2.4.6): o único h1 da página.
 * Use sr-only no className quando a tela não mostra um título visível.
 * O título da aba vem do metadata do layout.tsx de cada rota (2.4.2).
 */
export function PageHeading({ children, className }: PageHeadingProps) {
  return <h1 className={cn(className)}>{children}</h1>;
}
