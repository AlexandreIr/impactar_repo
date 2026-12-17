import type { Metadata } from "next";
import { DM_Sans, Outfit } from "next/font/google";

import { SessionGuard } from "@/components/session-guard";
import { SiteFooter } from "@/components/site-footer";
import { Toaster } from "@/components/ui/sonner";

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
  title: "Impactar · Formação docente",
  description: "Plataforma de formação de professores",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="pt-BR">
      <body className={`${dmSans.variable} ${outfit.variable} antialiased`}>
        <SessionGuard />
        {children}
        <SiteFooter />
        <Toaster richColors position="top-right" />
      </body>
    </html>
  );
}
