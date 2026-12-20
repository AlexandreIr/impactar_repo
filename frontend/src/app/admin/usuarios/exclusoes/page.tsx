"use client";

import { useCallback, useEffect, useState } from "react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { BackLink } from "@/components/back-link";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { PageHeading } from "@/components/page-heading";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { getErrorMessage } from "@/lib/api";
import { privacyService } from "@/services/privacy-service";
import type { DeletionRequest } from "@/types/privacy";

const dateTime = new Intl.DateTimeFormat("pt-BR", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "America/Sao_Paulo",
});

/** Pedidos de exclusão (S5-02): o admin só efetiva o que o titular pediu (D8). */
export default function DeletionRequestsPage() {
  const [requests, setRequests] = useState<DeletionRequest[] | null>(null);
  const [completing, setCompleting] = useState<DeletionRequest | null>(null);

  const load = useCallback(() => {
    privacyService
      .pendingRequests()
      .then(setRequests)
      .catch((error) => toast.error(getErrorMessage(error)));
  }, []);

  useEffect(load, [load]);

  const action = (request: DeletionRequest) => (
    <Button variant="destructive" size="sm" onClick={() => setCompleting(request)}>
      Efetivar exclusão
    </Button>
  );

  return (
    <>
      <AppHeader title="Administração" />
      <main className="mx-auto max-w-6xl space-y-6 px-4 py-8">
        <BackLink href="/admin/usuarios">Voltar para usuários</BackLink>
        <div>
          <PageHeading className="text-xl font-semibold">Pedidos de exclusão de dados</PageHeading>
          <p className="text-sm text-muted-foreground">
            Pedidos feitos pelos próprios titulares (LGPD). Efetivar anonimiza o cadastro e não pode ser desfeito;
            os certificados emitidos continuam válidos.
          </p>
        </div>

        {!requests && <p className="text-muted-foreground">Carregando...</p>}
        {requests?.length === 0 && (
          <p className="rounded-md border bg-card px-4 py-8 text-center text-sm text-muted-foreground">
            Nenhum pedido aberto.
          </p>
        )}

        {requests && requests.length > 0 && (
          <>
            <ul className="space-y-3 md:hidden">
              {requests.map((request) => (
                <li key={request.id} className="space-y-2 rounded-md border bg-card p-4 text-sm wrap-anywhere">
                  <p className="font-medium">{request.name}</p>
                  <p className="text-muted-foreground">{request.email}</p>
                  <p className="text-xs text-muted-foreground">
                    Pedido em {dateTime.format(new Date(request.requestedAt))}
                  </p>
                  {action(request)}
                </li>
              ))}
            </ul>
            <div className="hidden rounded-md border bg-card md:block">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Titular</TableHead>
                    <TableHead>E-mail</TableHead>
                    <TableHead>Pedido em</TableHead>
                    <TableHead className="text-right">Ação</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {requests.map((request) => (
                    <TableRow key={request.id}>
                      <TableCell className="font-medium">{request.name}</TableCell>
                      <TableCell>{request.email}</TableCell>
                      <TableCell>{dateTime.format(new Date(request.requestedAt))}</TableCell>
                      <TableCell className="text-right">{action(request)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          </>
        )}
      </main>

      {completing && (
        <ConfirmDialog
          title="Efetivar exclusão de dados"
          description={`Os dados de ${completing.name} serão anonimizados: nome, e-mail e ID funcional removidos, anotações e avisos apagados e a conta desativada. Não é possível desfazer. Os certificados emitidos continuam válidos.`}
          confirmLabel="Efetivar exclusão"
          destructive
          onConfirm={async () => {
            await privacyService.complete(completing.id);
            toast.success("Dados anonimizados.");
            load();
          }}
          onOpenChange={(open) => !open && setCompleting(null)}
        />
      )}
    </>
  );
}
