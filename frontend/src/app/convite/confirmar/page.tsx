"use client";

import { useState } from "react";
import Link from "next/link";
import { CheckCircle2, ShieldX } from "lucide-react";
import { toast } from "sonner";

import { AuthShell } from "@/components/brand/auth-shell";
import { PageHeading } from "@/components/page-heading";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { getErrorMessage, getErrorStatus } from "@/lib/api";
import { LOGIN_PATH } from "@/lib/auth";
import { cn } from "@/lib/utils";
import { inviteService } from "@/services/invite-service";

type PageState = "ready" | "invalid" | "done";

/**
 * Link do e-mail de confirmação. A conta só é criada no clique do botão: antivírus de e-mail
 * abrem os links sozinhos e gastariam a confirmação antes do professor.
 */
export default function ConfirmSignupPage() {
  const [state, setState] = useState<PageState>("ready");
  const [pending, setPending] = useState(false);
  const [functionalIdIgnored, setFunctionalIdIgnored] = useState(false);

  async function handleConfirm() {
    // Lido no clique: evita exigir Suspense para useSearchParams
    const token = new URLSearchParams(window.location.search).get("token");
    if (!token) {
      setState("invalid");
      return;
    }
    setPending(true);
    try {
      const result = await inviteService.confirm(token);
      setFunctionalIdIgnored(result.functionalIdIgnored);
      setState("done");
    } catch (error) {
      // Só o 400 invalida o link; sem conexão ou servidor acordando, o botão continua disponível
      if (getErrorStatus(error) === 400) setState("invalid");
      else toast.error(getErrorMessage(error));
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthShell>
      <Card className="w-full">
        {state === "ready" && (
          <>
            <CardHeader>
              <CardTitle className="text-2xl">
                <PageHeading className="[font-weight:inherit]">Confirmar cadastro</PageHeading>
              </CardTitle>
              <CardDescription>Falta só este passo para criar a sua conta.</CardDescription>
            </CardHeader>
            <CardContent>
              <Button variant="action" className="h-10 w-full" onClick={handleConfirm} disabled={pending}>
                {pending ? "Confirmando..." : "Confirmar e criar conta"}
              </Button>
            </CardContent>
          </>
        )}

        {state === "invalid" && (
          <>
            <CardHeader>
              <ShieldX className="size-8 text-destructive" />
              <CardTitle className="text-2xl">
                <PageHeading className="[font-weight:inherit]">Link inválido ou expirado</PageHeading>
              </CardTitle>
              <CardDescription>
                Se você já confirmou, é só entrar. Se não, abra o convite de novo e refaça o cadastro: o link de
                confirmação vale por 24 horas, e só o do último e-mail funciona.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Link href={LOGIN_PATH} className={cn(buttonVariants({ variant: "outline" }), "h-10 w-full")}>
                Ir para o login
              </Link>
            </CardContent>
          </>
        )}

        {state === "done" && (
          <>
            <CardHeader>
              <CheckCircle2 className="size-8 text-primary" />
              <CardTitle className="text-2xl">
                <PageHeading className="[font-weight:inherit]">Conta criada</PageHeading>
              </CardTitle>
              <CardDescription>Entre com o e-mail e a senha que você escolheu.</CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              {functionalIdIgnored && (
                <p className="rounded-md bg-muted px-3 py-2 text-sm">
                  O ID funcional informado já pertence a outro usuário e não foi salvo. Fale com a administração para
                  corrigir.
                </p>
              )}
              <Link href={LOGIN_PATH} className={cn(buttonVariants({ variant: "action" }), "h-10 w-full")}>
                Entrar
              </Link>
            </CardContent>
          </>
        )}
      </Card>
    </AuthShell>
  );
}
