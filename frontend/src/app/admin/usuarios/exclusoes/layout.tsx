import type { Metadata } from "next";

// Título da aba (S5-03, WCAG 2.4.2). A página é client component e não exporta metadata.
export const metadata: Metadata = {
  // absolute + template: o título desta rota não perde o sufixo e as rotas filhas continuam com ele
  title: { absolute: "Pedidos de exclusão de dados · Impactar", template: "%s · Impactar" },
};

export default function Layout({ children }: { children: React.ReactNode }) {
  return children;
}
