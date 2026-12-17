"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";
import { toast } from "sonner";

import { InviteFormDialog } from "@/components/admin/invites/invite-form-dialog";
import { InviteLinkDialog } from "@/components/admin/invites/invite-link-dialog";
import { AppHeader } from "@/components/app-header";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { getErrorMessage } from "@/lib/api";
import { inviteService } from "@/services/invite-service";
import type { PageResponse } from "@/types/api";
import type { CreatedInvite, Invite, InviteStatus } from "@/types/invite";

const STATUS: Record<InviteStatus, { label: string; variant: "default" | "secondary" | "outline" | "destructive" }> = {
  ATIVO: { label: "Ativo", variant: "default" },
  ESGOTADO: { label: "Esgotado", variant: "secondary" },
  EXPIRADO: { label: "Expirado", variant: "outline" },
  REVOGADO: { label: "Revogado", variant: "destructive" },
};

function StatusBadge({ status }: { status: InviteStatus }) {
  return <Badge variant={STATUS[status].variant}>{STATUS[status].label}</Badge>;
}

function usesOf(invite: Invite): string {
  return invite.maxUses === null ? `${invite.usedCount}` : `${invite.usedCount} de ${invite.maxUses}`;
}

/** expiresAt é a meia-noite seguinte ao último dia: recua 1 ms para mostrar o último dia válido. */
function validityOf(invite: Invite): string {
  if (!invite.expiresAt) return "Permanente";
  const lastMoment = new Date(new Date(invite.expiresAt).getTime() - 1);
  return `Até ${lastMoment.toLocaleDateString("pt-BR", { timeZone: "America/Sao_Paulo" })}`;
}

export default function AdminInvitesPage() {
  const [page, setPage] = useState(0);
  const [reloadKey, setReloadKey] = useState(0);
  const [result, setResult] = useState<PageResponse<Invite> | null>(null);
  const [loading, setLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const [created, setCreated] = useState<CreatedInvite | null>(null);
  const [revoking, setRevoking] = useState<Invite | null>(null);

  useEffect(() => {
    let cancelled = false;
    inviteService
      .list(page)
      .then((data) => {
        if (!cancelled) setResult(data);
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
  }, [page, reloadKey]);

  function refetch(nextPage: number) {
    setLoading(true);
    setPage(nextPage);
    setReloadKey((key) => key + 1);
  }

  const invites = result?.content ?? [];
  const totalPages = result?.totalPages ?? 0;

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

        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-xl font-semibold">Convites</h2>
            <p className="text-sm text-muted-foreground">
              Links para os professores criarem a própria conta. Revogar vale na hora.
            </p>
          </div>
          <Button className="h-10 sm:h-8" onClick={() => setCreating(true)}>
            Novo convite
          </Button>
        </div>

        {!result && loading && <p className="text-muted-foreground">Carregando...</p>}

        {result && invites.length === 0 && !loading && (
          <p className="rounded-md border bg-card px-4 py-8 text-center text-sm text-muted-foreground">
            Nenhum convite criado ainda.
          </p>
        )}

        {invites.length > 0 && (
          <div className={loading ? "opacity-60" : undefined}>
            {/* Celular: cards */}
            <ul className="space-y-3 md:hidden">
              {invites.map((invite) => (
                <li key={invite.id} className="space-y-2 rounded-md border bg-card p-4 text-sm">
                  <div className="flex items-start justify-between gap-3">
                    <p className="min-w-0 font-medium wrap-anywhere">{invite.label}</p>
                    <StatusBadge status={invite.status} />
                  </div>
                  <p className="text-muted-foreground">
                    {invite.directorateName ?? "Geral"} · {validityOf(invite)} · Usos: {usesOf(invite)}
                  </p>
                  {invite.allowedEmailDomain && (
                    <p className="wrap-anywhere text-muted-foreground">@{invite.allowedEmailDomain}</p>
                  )}
                  {invite.status !== "REVOGADO" && (
                    <Button variant="outline" className="h-10 w-full" onClick={() => setRevoking(invite)}>
                      Revogar
                    </Button>
                  )}
                </li>
              ))}
            </ul>

            <div className="hidden rounded-md border bg-card md:block">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Convite</TableHead>
                    <TableHead>Abrangência</TableHead>
                    <TableHead>Validade</TableHead>
                    <TableHead>Usos</TableHead>
                    <TableHead>Situação</TableHead>
                    <TableHead className="text-right">Ações</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {invites.map((invite) => (
                    <TableRow key={invite.id}>
                      <TableCell className="whitespace-normal">
                        <span className="block font-medium wrap-anywhere">{invite.label}</span>
                        {invite.allowedEmailDomain && (
                          <span className="block wrap-anywhere text-muted-foreground">@{invite.allowedEmailDomain}</span>
                        )}
                      </TableCell>
                      <TableCell className="whitespace-normal">{invite.directorateName ?? "Geral"}</TableCell>
                      <TableCell>{validityOf(invite)}</TableCell>
                      <TableCell>{usesOf(invite)}</TableCell>
                      <TableCell>
                        <StatusBadge status={invite.status} />
                      </TableCell>
                      <TableCell className="text-right">
                        {invite.status !== "REVOGADO" && (
                          <Button size="sm" variant="ghost" onClick={() => setRevoking(invite)}>
                            Revogar
                          </Button>
                        )}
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
      </main>

      {creating && (
        <InviteFormDialog
          onOpenChange={setCreating}
          onCreated={(next) => {
            setCreating(false);
            setCreated(next);
            refetch(0);
          }}
        />
      )}

      {created && <InviteLinkDialog created={created} onClose={() => setCreated(null)} />}

      {revoking && (
        <ConfirmDialog
          title="Revogar convite"
          description={`O link "${revoking.label}" deixa de funcionar agora, inclusive para quem se cadastrou e ainda não confirmou o e-mail. Contas já criadas continuam. Não é possível desfazer.`}
          confirmLabel="Revogar"
          destructive
          onConfirm={async () => {
            await inviteService.revoke(revoking.id);
            toast.success("Convite revogado.");
            refetch(page);
          }}
          onOpenChange={(open) => !open && setRevoking(null)}
        />
      )}
    </>
  );
}
