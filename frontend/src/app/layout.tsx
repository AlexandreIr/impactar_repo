import type { Metadata } from "next";
import { DM_Sans, Outfit } from "next/font/google";

import { SessionGuard } from "@/components/session-guard";
import { SkipLink } from "@/components/skip-link";
import { SiteFooter } from "@/components/site-footer";
import { Toaster } from "@/components/ui/sonner";
import { VLibrasWidget } from "@/components/vlibras-widget";

import "./globals.css";

// Identidade Impactar: DM Sans no corpo, Outfit nos títulos (variáveis usadas em globals.css)
const dmSans = DM_Sans({
  variable: "--font-dm-sans",
  subsets: ["latin"],
  weight: ["400", "500", "700"],
  display: "swap",
});

const outfit = Outfit({
  variable: "--font-outfit",
  subsets: ["latin"],
  weight: ["600"],
  display: "swap",
});

export const metadata: Metadata = {
  // Cada tela define o próprio título (PageHeading ou metadata): "<tela> · Impactar" (WCAG 2.4.2)
  title: { default: "Impactar · Formação docente", template: "%s · Impactar" },
  description: "Plataforma de formação de professores",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="pt-BR">
      <body className={`${dmSans.variable} ${outfit.variable} antialiased group/body flex min-h-dvh flex-col`}>
        <SkipLink />
        <SessionGuard />
        {/* Ocupa o espaço que sobra: em página curta, o rodapé fica no fim da tela */}
        <div className="flex grow flex-col [&>main]:w-full">{children}</div>
        <SiteFooter />
        <Toaster richColors position="top-right" />
        <VLibrasWidget />
      </body>
    </html>
  );
}
