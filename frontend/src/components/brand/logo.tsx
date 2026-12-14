import { cn } from "@/lib/utils";

interface LogoProps {
  /** "light" para fundos escuros (ocre, azul petróleo). */
  tone?: "default" | "light";
  size?: "sm" | "md" | "lg";
  className?: string;
}

const SIZES = {
  sm: { name: "text-lg", tagline: "text-[0.55rem]" },
  md: { name: "text-2xl", tagline: "text-[0.65rem]" },
  lg: { name: "text-3xl", tagline: "text-xs" },
};

/**
 * Logo PROVISÓRIO em texto: IMPACTAR + FORMAÇÃO DOCENTE.
 * Quando o SVG oficial chegar, troque o conteúdo deste componente por <Image src="/logo.svg" ... />:
 * cabeçalho, login e demais telas usam só este componente.
 */
export function Logo({ tone = "default", size = "md", className }: LogoProps) {
  const sizes = SIZES[size];
  return (
    <span className={cn("inline-flex flex-col leading-none", className)} aria-label="Impactar · Formação docente">
      <span
        className={cn(
          "font-heading font-semibold tracking-[0.12em]",
          sizes.name,
          tone === "light" ? "text-white" : "text-primary",
        )}
      >
        IMPACTAR
      </span>
      <span
        className={cn(
          "mt-1 font-bold tracking-[0.3em]",
          sizes.tagline,
          tone === "light" ? "text-white/80" : "text-brand-sky",
        )}
      >
        FORMAÇÃO DOCENTE
      </span>
    </span>
  );
}
