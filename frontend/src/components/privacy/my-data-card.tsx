"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Download } from "lucide-react";
import { toast } from "sonner";

import { ConfirmDialog } from "@/components/confirm-dialog";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { getErrorMessage } from "@/lib/api";
import { saveBlob } from "@/lib/download";
import { privacyService } from "@/services/privacy-service";
import type { DeletionStatus } from "@/types/privacy";

const dateTime = new Intl.DateTimeFormat("pt-BR", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "America/Sao_Paulo",
});

/** Direitos do titular (S5-02, LGPD), dentro do Perfil. */
export function MyDataCard() {
  const [status, setStatus] = useState<DeletionStatus | null>(null);
  const [exporting, setExporting] = useState(false);
  const [confirming, setConfirming] = useState<"request" | "cancel" | null>(null);

  useEffect(() => {
    privacyService
      .deletionStatus()
      .then(setStatus)
      .catch((error) => toast.error(getErrorMessage(error)));
  }, []);

  async function handleExport() {
    setExporting(true);
    try {
      saveBlob(await privacyService.exportMyData(), "meus-dados-impactar.json");
    } catch (error) {
      toast.error(getErrorMessage(error, "Não foi possível gerar o arquivo. Tente novamente."));
    } finally {
      setExporting(false);
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-base">Meus dados</CardTitle>
        <CardDescription>
          Seus direitos pela LGPD. Veja os detalhes na{" "}
          <Link href="/privacidade" className="text-primary underline underline-offset-2">
            política de privacidade
          </Link>
          .
        </CardDescription>
      </CardHeader>
      <CardContent className="space-y-6">
        <div className="space-y-2">
          <p className="text-sm text-muted-foreground">
            Arquivo com tudo o que a plataforma guarda sobre você: cadastro, cursos, progresso, anotações,
            avaliações, certificados e avisos.
          </p>
          <Button variant="outline" onClick={handleExport} disabled={exporting}>
            <Download className="size-4" /> {exporting ? "Gerando..." : "Baixar meus dados"}
          </Button>
        </div>

        <div className="space-y-2 border-t pt-6">
          <h3 className="text-sm font-medium">Exclusão dos meus dados</h3>
          {!status ? (
            <p className="text-sm text-muted-foreground">Carregando...</p>
          ) : status.pending ? (
            <>
              <p role="status" className="text-sm text-muted-foreground">
                Pedido enviado em {status.requestedAt ? dateTime.format(new Date(status.requestedAt)) : "—"}. A
                administração vai efetivar a exclusão; até lá você pode cancelar.
              </p>
              <Button variant="outline" onClick={() => setConfirming("cancel")}>
                Cancelar pedido
              </Button>
            </>
          ) : (
            <>
              <p className="text-sm text-muted-foreground">
                Seu nome, e-mail e ID funcional são removidos, as anotações apagadas e a conta deixa de funcionar.
                Os certificados já emitidos continuam válidos.
              </p>
              <Button variant="destructive" onClick={() => setConfirming("request")}>
                Solicitar exclusão dos meus dados
              </Button>
            </>
          )}
        </div>
      </CardContent>

      {confirming === "request" && (
        <ConfirmDialog
          title="Solicitar exclusão dos seus dados"
          description="Depois que a administração efetivar o pedido, não será possível desfazer: você perde o acesso e as anotações são apagadas. Os certificados já emitidos continuam válidos. Baixe seus dados antes, se quiser guardar uma cópia."
          confirmLabel="Solicitar exclusão"
          destructive
          onConfirm={async () => {
            setStatus(await privacyService.requestDeletion());
            toast.success("Pedido enviado à administração.");
          }}
          onOpenChange={(open) => !open && setConfirming(null)}
        />
      )}
      {confirming === "cancel" && (
        <ConfirmDialog
          title="Cancelar pedido de exclusão"
          description="Seus dados continuam na plataforma e a conta segue funcionando."
          confirmLabel="Cancelar pedido"
          onConfirm={async () => {
            await privacyService.cancelDeletion();
            setStatus({ pending: false, requestedAt: null });
            toast.success("Pedido cancelado.");
          }}
          onOpenChange={(open) => !open && setConfirming(null)}
        />
      )}
    </Card>
  );
}
