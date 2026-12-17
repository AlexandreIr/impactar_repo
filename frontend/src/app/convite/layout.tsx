import type { Metadata } from "next";

/** O token vai na URL: fora dos buscadores e sem Referer para outros sites. */
export const metadata: Metadata = {
  title: "Cadastro · Impactar",
  robots: { index: false, follow: false },
  referrer: "no-referrer",
};

export default function InviteLayout({ children }: { children: React.ReactNode }) {
  return children;
}
