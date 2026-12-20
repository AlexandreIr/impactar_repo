"use client";

/**
 * Primeiro item da página no Tab (S5-03, WCAG 2.4.1). Fica invisível até receber foco
 * e leva o foco ao <main> da tela, pulando o header. Toda tela tem um único <main>.
 */
export function SkipLink() {
  const goToMain = (event: React.MouseEvent<HTMLAnchorElement>) => {
    const main = document.querySelector("main");
    if (!main) return;
    event.preventDefault();
    if (!main.hasAttribute("tabindex")) main.setAttribute("tabindex", "-1");
    main.focus({ preventScroll: true });
    main.scrollIntoView({ block: "start" });
  };

  return (
    <a
      href="#conteudo"
      onClick={goToMain}
      className="sr-only rounded-md bg-primary text-sm font-medium text-primary-foreground shadow-lg focus:not-sr-only focus:fixed focus:px-4 focus:py-2.5 focus:top-2 focus:left-2 focus:z-[100] focus:outline-2 focus:outline-offset-2 focus:outline-white"
    >
      Ir para o conteúdo
    </a>
  );
}
