"use client";

import { useEffect, useState } from "react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { BackLink } from "@/components/back-link";
import { PageHeading } from "@/components/page-heading";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { getErrorMessage } from "@/lib/api";
import { todayInSaoPaulo } from "@/lib/dates";
import { ROLE_LABELS } from "@/lib/roles";
import { cn } from "@/lib/utils";
import { auditService } from "@/services/audit-service";
import type { PageResponse } from "@/types/api";
import type { AuditCategory, AuditEntry, AuditFilter } from "@/types/audit";

const SEARCH_DELAY_MS = 400;

const CATEGORIES: { value: AuditCategory; label: string }[] = [
  { value: "USERS", label: "Usuários e importações" },
  { value: "INVITES", label: "Convites" },
  { value: "CONTENT", label: "Cursos e aulas" },
  { value: "TRAILS", label: "Trilhas e atribuições" },
  { value: "EXPORTS", label: "Exportações" },
];

const NO_FILTER: AuditFilter = { category: "", search: "", from: "", to: "" };

const dateTime = new Intl.DateTimeFormat("pt-BR", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "America/Sao_Paulo",
});

/** "Trilha X · Ana Souza"; vazio em importação e exportação. */
function targetOf(entry: AuditEntry): string {
  const user = entry.hasTargetUser ? (entry.targetUserName ?? "Usuário excluído") : null;
  return [entry.targetLabel, user].filter(Boolean).join(" · ");
}

export default function AuditPage() {
  const [filter, setFilter] = useState<AuditFilter>(NO_FILTER);
  const [searchText, setSearchText] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<AuditEntry> | null>(null);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  function applyFilter(changes: Partial<AuditFilter>) {
    setFilter((current) => ({ ...current, ...changes }));
    setPage(0);
    setLoading(true);
  }

  useEffect(() => {
    if (searchText === filter.search) return;
    const timer = window.setTimeout(() => applyFilter({ search: searchText }), SEARCH_DELAY_MS);
    return () => window.clearTimeout(timer);
  }, [searchText, filter.search]);

  useEffect(() => {
    let cancelled = false;
    auditService
      .list(filter, page)
      .then((data) => {
        if (cancelled) return;
        setResult(data);
        setFailed(false);
      })
      .catch((error) => {
        if (cancelled) return;
        // Registros de outro filtro na tela seriam lidos como se fossem deste
        setResult(null);
        setFailed(true);
        toast.error(getErrorMessage(error));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [filter, page]);

  const entries = result?.content ?? [];
  const totalPages = result?.totalPages ?? 0;
  const filtering = !!(searchText || filter.category || filter.from || filter.to);
  const today = todayInSaoPaulo();

  function goTo(nextPage: number) {
    setLoading(true);
    setPage(nextPage);
    window.scrollTo({ top: 0 });
  }

  return (
    <>
      <AppHeader title="Administração" />
      <main className="mx-auto max-w-6xl space-y-6 px-4 py-8">
        <BackLink href="/admin/painel">Voltar para o painel</BackLink>

        <div>
          <PageHeading className="text-xl font-semibold">Auditoria</PageHeading>
          <p className="text-sm text-muted-foreground">
            O que administradores e instrutores fizeram nos últimos 12 meses.
          </p>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div className="space-y-2">
            <Label htmlFor="audit-search">Pessoa ou item</Label>
            <Input
              id="audit-search"
              type="search"
              placeholder="Nome, e-mail ou título"
              maxLength={200}
              value={searchText}
              onChange={(event) => setSearchText(event.target.value)}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="audit-category">Tipo</Label>
            <NativeSelect
              id="audit-category"
              value={filter.category}
              onChange={(event) => applyFilter({ category: event.target.value as AuditFilter["category"] })}
            >
              <option value="">Todos</option>
              {CATEGORIES.map((category) => (
                <option key={category.value} value={category.value}>
                  {category.label}
                </option>
              ))}
            </NativeSelect>
          </div>
          <div className="space-y-2">
            <Label htmlFor="audit-from">De</Label>
            <Input
              id="audit-from"
              type="date"
              max={filter.to || today}
              value={filter.from}
              onChange={(event) => applyFilter({ from: event.target.value })}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="audit-to">Até</Label>
            <Input
              id="audit-to"
              type="date"
              min={filter.from || undefined}
              max={today}
              value={filter.to}
              onChange={(event) => applyFilter({ to: event.target.value })}
            />
          </div>
        </div>

        <div className="flex min-h-8 flex-wrap items-center justify-between gap-2 text-sm text-muted-foreground">
          <p role="status">
            {loading
              ? "Carregando..."
              : result &&
                `${result.totalElements.toLocaleString("pt-BR")} ${result.totalElements === 1 ? "registro" : "registros"}`}
          </p>
          {filtering && (
            <Button
              variant="ghost"
              size="sm"
              onClick={() => {
                setSearchText("");
                applyFilter(NO_FILTER);
              }}
            >
              Limpar filtros
            </Button>
          )}
        </div>

        {failed && !loading && (
          <p className="text-sm text-muted-foreground">
            Não foi possível carregar os registros. Mude o filtro ou atualize a página.
          </p>
        )}

        {result && entries.length === 0 && !loading && (
          <p className="rounded-md border bg-card px-4 py-8 text-center text-sm text-muted-foreground">
            {filtering ? "Nenhum registro com esses filtros." : "Nenhuma ação registrada ainda."}
          </p>
        )}

        {entries.length > 0 && (
          <div className={cn(loading && "opacity-60")}>
            {/* Celular e tablet: cards */}
            <ul className="space-y-3 lg:hidden">
              {entries.map((entry) => (
                <li key={entry.id} className="space-y-1 rounded-md border bg-card p-4 text-sm wrap-anywhere">
                  <p className="font-medium">{entry.action}</p>
                  {targetOf(entry) && <p>{targetOf(entry)}</p>}
                  {entry.details && <p className="text-muted-foreground">{entry.details}</p>}
                  <p className="text-xs text-muted-foreground">
                    {entry.actorName ?? "Usuário excluído"} ({ROLE_LABELS[entry.actorRole]}) ·{" "}
                    {dateTime.format(new Date(entry.createdAt))}
                  </p>
                </li>
              ))}
            </ul>

            <div className="hidden rounded-md border bg-card lg:block">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Data</TableHead>
                    <TableHead>Quem</TableHead>
                    <TableHead>Ação</TableHead>
                    <TableHead>Item</TableHead>
                    <TableHead>Detalhes</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {entries.map((entry) => (
                    <TableRow key={entry.id} className="align-top">
                      <TableCell className="align-top">{dateTime.format(new Date(entry.createdAt))}</TableCell>
                      <TableCell className="max-w-48 whitespace-normal align-top wrap-anywhere">
                        <span className="block font-medium">{entry.actorName ?? "Usuário excluído"}</span>
                        <span className="block text-xs text-muted-foreground">{ROLE_LABELS[entry.actorRole]}</span>
                      </TableCell>
                      <TableCell className="whitespace-normal align-top">{entry.action}</TableCell>
                      <TableCell className="max-w-64 whitespace-normal align-top wrap-anywhere">
                        {targetOf(entry) || "—"}
                      </TableCell>
                      <TableCell className="max-w-80 whitespace-normal align-top text-muted-foreground wrap-anywhere">
                        {entry.details ?? "—"}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          </div>
        )}

        {totalPages > 1 && (
          <div className="flex items-center justify-end gap-2">
            <span className="text-sm text-muted-foreground">
              Página {page + 1} de {totalPages}
            </span>
            <Button variant="outline" disabled={loading || page === 0} onClick={() => goTo(page - 1)}>
              Anterior
            </Button>
            <Button variant="outline" disabled={loading || page + 1 >= totalPages} onClick={() => goTo(page + 1)}>
              Próxima
            </Button>
          </div>
        )}
      </main>
    </>
  );
}
