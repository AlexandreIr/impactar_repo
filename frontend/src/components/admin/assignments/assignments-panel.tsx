"use client";

import { useEffect, useState, type FormEvent } from "react";
import { toast } from "sonner";

import { AssignmentForm } from "@/components/admin/assignments/assignment-form";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { AssignmentStatusBadge } from "@/components/learning/assignment-info";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { getErrorMessage } from "@/lib/api";
import { formatDateOnly } from "@/lib/dates";
import { trailAdminService } from "@/services/trail-admin-service";
import type { PageResponse } from "@/types/api";
import type { AssignmentStatus, TrailAssignment } from "@/types/trail";

interface AssignmentsPanelProps {
  trailId: string;
  published: boolean;
}

/** Aba "Atribuições" da trilha: formulário e alunos atribuídos. */
export function AssignmentsPanel({ trailId, published }: AssignmentsPanelProps) {
  const [searchInput, setSearchInput] = useState("");
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<AssignmentStatus | "">("");
  const [page, setPage] = useState(0);
  const [reloadKey, setReloadKey] = useState(0);
  const [result, setResult] = useState<PageResponse<TrailAssignment> | null>(null);
  const [loading, setLoading] = useState(true);
  const [removing, setRemoving] = useState<TrailAssignment | null>(null);

  useEffect(() => {
    let cancelled = false;
    trailAdminService
      .listAssignments(trailId, { search: query || undefined, status: status || undefined, page })
      .then((data) => {
        if (cancelled) return;
        setResult(data);
        // Removeu o último aluno da última página: volta uma
        if (data.content.length === 0 && data.totalPages > 0) setPage(data.totalPages - 1);
      })
      .catch((error) => {
        if (!cancelled) toast.error(getErrorMessage(error));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [trailId, query, status, page, reloadKey]);

  function refetch(nextPage: number) {
    setLoading(true);
    setPage(nextPage);
    setReloadKey((key) => key + 1);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setQuery(searchInput.trim());
    refetch(0);
  }

  const assignments = result?.content ?? [];
  const totalPages = result?.totalPages ?? 0;
  const filtered = query !== "" || status !== "";

  return (
    <div className="space-y-6">
      {published ? (
        <AssignmentForm trailId={trailId} onAssigned={() => refetch(0)} />
      ) : (
        <p className="rounded-md border bg-card px-4 py-3 text-sm text-muted-foreground">
          Publique a trilha para atribuí-la a alunos.
        </p>
      )}

      <section className="space-y-4">
        <h3 className="text-base font-semibold">
          Alunos com a trilha atribuída
          {result && <span className="ml-2 font-normal text-muted-foreground">{result.totalElements}</span>}
        </h3>

        <div className="flex flex-col gap-2 sm:flex-row">
          <form onSubmit={handleSearch} className="flex flex-1 gap-2">
            <Input
              aria-label="Buscar aluno"
              placeholder="Buscar por nome ou e-mail"
              className="h-10 sm:h-8 sm:max-w-sm"
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
            />
            <Button type="submit" variant="outline" className="h-10 sm:h-8">
              Buscar
            </Button>
          </form>
          <select
            aria-label="Filtrar por situação"
            className="h-10 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 sm:h-8"
            value={status}
            onChange={(event) => {
              setStatus(event.target.value as AssignmentStatus | "");
              refetch(0);
            }}
          >
            <option value="">Todas as situações</option>
            <option value="EM_DIA">Em dia</option>
            <option value="ATRASADA">Atrasada</option>
            <option value="CONCLUIDA">Concluída</option>
          </select>
        </div>

        {!result && loading && <p className="text-sm text-muted-foreground">Carregando...</p>}

        {result && assignments.length === 0 && !loading && (
          <p className="rounded-md border bg-card px-4 py-8 text-center text-sm text-muted-foreground">
            {filtered ? "Nenhum aluno encontrado com este filtro." : "Nenhum aluno recebeu esta trilha ainda."}
          </p>
        )}

        {assignments.length > 0 && (
          <div className={loading ? "opacity-60" : undefined}>
            {/* Celular: cards */}
            <ul className="space-y-3 md:hidden">
              {assignments.map((item) => (
                <li key={item.userId} className="space-y-2 rounded-md border bg-card p-4 text-sm">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <p className="font-medium wrap-anywhere">{item.name}</p>
                      <p className="wrap-anywhere text-muted-foreground">{item.email}</p>
                      {item.schoolName && <p className="text-muted-foreground">{item.schoolName}</p>}
                    </div>
                    <AssignmentStatusBadge status={item.status} />
                  </div>
                  <div className="flex items-center justify-between gap-3">
                    <p>
                      {item.percent}% · <DueDate item={item} />
                    </p>
                    <Button variant="outline" className="h-10" onClick={() => setRemoving(item)}>
                      Remover
                    </Button>
                  </div>
                </li>
              ))}
            </ul>

            <div className="hidden rounded-md border bg-card md:block">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Aluno</TableHead>
                    <TableHead>Escola</TableHead>
                    <TableHead>Prazo</TableHead>
                    <TableHead>Progresso</TableHead>
                    <TableHead>Situação</TableHead>
                    <TableHead className="text-right">Ações</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {assignments.map((item) => (
                    <TableRow key={item.userId}>
                      <TableCell className="whitespace-normal">
                        <span className="block font-medium wrap-anywhere">{item.name}</span>
                        <span className="block wrap-anywhere text-muted-foreground">{item.email}</span>
                      </TableCell>
                      <TableCell className="whitespace-normal text-muted-foreground">{item.schoolName ?? "—"}</TableCell>
                      <TableCell>
                        <DueDate item={item} />
                      </TableCell>
                      <TableCell>{item.percent}%</TableCell>
                      <TableCell>
                        <AssignmentStatusBadge status={item.status} />
                      </TableCell>
                      <TableCell className="text-right">
                        <Button size="sm" variant="ghost" onClick={() => setRemoving(item)}>
                          Remover
                        </Button>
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
            <Button
              variant="outline"
              className="h-10 sm:h-8"
              disabled={loading || page === 0}
              onClick={() => refetch(page - 1)}
            >
              Anterior
            </Button>
            <Button
              variant="outline"
              className="h-10 sm:h-8"
              disabled={loading || page + 1 >= totalPages}
              onClick={() => refetch(page + 1)}
            >
              Próxima
            </Button>
          </div>
        )}
      </section>

      {removing && (
        <ConfirmDialog
          title="Remover atribuição"
          description={`${removing.mandatory ? "A trilha deixa de ser obrigatória para" : "A atribuição será removida de"} ${removing.name}. A matrícula, o progresso e o certificado continuam.`}
          confirmLabel="Remover"
          destructive
          onConfirm={async () => {
            await trailAdminService.unassign(trailId, removing.userId);
            toast.success("Atribuição removida.");
            refetch(page);
          }}
          onOpenChange={(open) => !open && setRemoving(null)}
        />
      )}
    </div>
  );
}

function DueDate({ item }: { item: TrailAssignment }) {
  if (!item.mandatory) return <Badge variant="outline">Opcional</Badge>;
  return item.dueDate ? formatDateOnly(item.dueDate) : "Sem prazo";
}
