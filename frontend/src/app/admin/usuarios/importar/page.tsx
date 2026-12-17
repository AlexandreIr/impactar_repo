"use client";

import { useState } from "react";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";

import { ImportPanel } from "@/components/admin/import/import-panel";
import { AppHeader } from "@/components/app-header";
import { cn } from "@/lib/utils";
import type { ImportType } from "@/types/import";

const TABS: { type: ImportType; label: string }[] = [
  { type: "organization", label: "1. Estrutura" },
  { type: "users", label: "2. Usuários" },
];

const FORMAT_NOTE = (
  <p>
    Arquivo CSV em UTF-8 (no Excel: <strong>Salvar como › CSV UTF-8</strong>), separado por ponto e vírgula ou
    vírgula, até 2.000 linhas e 2 MB.
  </p>
);

export default function ImportsPage() {
  const [tab, setTab] = useState<ImportType>("organization");

  return (
    <>
      <AppHeader title="Administração" />
      <main className="mx-auto max-w-6xl space-y-6 px-4 py-8">
        <Link
          href="/admin/usuarios"
          className="inline-flex min-h-10 items-center gap-1 text-sm text-muted-foreground hover:text-foreground sm:min-h-0"
        >
          <ArrowLeft className="size-4" /> Voltar para usuários
        </Link>

        <div>
          <h2 className="text-xl font-semibold">Importações</h2>
          <p className="text-sm text-muted-foreground">
            Cadastre diretorias, escolas e usuários a partir de planilhas. Importe a estrutura antes dos usuários.
          </p>
        </div>

        <div className="flex gap-1 border-b" role="tablist">
          {TABS.map((item) => (
            <button
              key={item.type}
              type="button"
              role="tab"
              aria-selected={tab === item.type}
              onClick={() => setTab(item.type)}
              className={cn(
                "-mb-px border-b-2 px-4 py-2 text-sm transition-colors",
                tab === item.type
                  ? "border-primary font-medium text-foreground"
                  : "border-transparent text-muted-foreground hover:text-foreground",
              )}
            >
              {item.label}
            </button>
          ))}
        </div>

        {tab === "organization" ? (
          <ImportPanel
            key="organization"
            type="organization"
            instructions={
              <>
                <p>
                  Colunas: <code>diretoria;escola</code>. Uma linha por escola. Nomes já cadastrados são reconhecidos
                  sem diferenciar maiúsculas e não são alterados.
                </p>
                {FORMAT_NOTE}
              </>
            }
          />
        ) : (
          <ImportPanel
            key="users"
            type="users"
            instructions={
              <>
                <p>
                  Colunas: <code>nome;email;id_funcional;diretoria;escola</code>. Todos são criados como{" "}
                  <strong>aluno</strong>; para tornar alguém instrutor ou administrador, edite o usuário na tela de
                  usuários. Diretoria e escola precisam estar cadastradas.
                </p>
                <p>
                  E-mail já cadastrado: só escola e ID funcional são atualizados. Nome, perfil e senha não mudam e
                  nenhum e-mail é enviado. Usuários novos recebem o e-mail de acesso pela fila diária.
                </p>
                {FORMAT_NOTE}
              </>
            }
          />
        )}
      </main>
    </>
  );
}
