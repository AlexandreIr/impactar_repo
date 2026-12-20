"use client";

import { useEffect } from "react";

/** Widget oficial do VLibras (gov.br). Tradução do conteúdo para Libras (S5-03, decisão D4). */
const VLIBRAS_URL = "https://vlibras.gov.br/app";

declare global {
  interface Window {
    VLibras?: { Widget: new (rootPath: string) => unknown };
  }
}

/**
 * Botão flutuante do VLibras, fora do header (regra de interface). Montado uma vez no layout raiz.
 * O script do plugin inicializa no evento load da janela; como em app de página única ele
 * carrega depois desse evento, chamamos o window.onload que o próprio plugin registra.
 */
export function VLibrasWidget() {
  useEffect(() => {
    if (document.getElementById("vlibras-plugin-script")) return;
    const script = document.createElement("script");
    script.id = "vlibras-plugin-script";
    script.src = `${VLIBRAS_URL}/vlibras-plugin.js`;
    script.async = true;
    script.onload = () => {
      if (!window.VLibras) return;
      new window.VLibras.Widget(VLIBRAS_URL);
      if (typeof window.onload === "function") window.onload(new Event("load"));
    };
    document.body.appendChild(script);
  }, []);

  // Marcação exigida pelo plugin (atributos vw*); o conteúdo é montado por ele
  return (
    <div {...{ vw: "" }} className="enabled" suppressHydrationWarning>
      <div {...{ "vw-access-button": "" }} className="active" />
      <div {...{ "vw-plugin-wrapper": "" }}>
        <div className="vw-plugin-top-wrapper" />
      </div>
    </div>
  );
}
