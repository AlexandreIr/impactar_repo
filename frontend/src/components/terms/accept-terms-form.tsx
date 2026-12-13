"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { toast } from "sonner";

import { LogoutButton } from "@/components/logout-button";
import { Button, buttonVariants } from "@/components/ui/button";
import { TERMS_VERSION } from "@/content/termo-de-uso";
import { getErrorMessage, getErrorStatus } from "@/lib/api";
import { CHANGE_PASSWORD_PATH, homeFor } from "@/lib/auth";
import { authService } from "@/services/auth-service";
import type { Me } from "@/types/auth";

/**
 * Aceite do termo. Aparece só se o termo vigente estiver pendente;
 * quem já aceitou vê apenas o link de volta (página em modo leitura).
 */
export function AcceptTermsForm() {
  const [me, setMe] = useState<Me | null>(null);
  const [agreed, setAgreed] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [redirecting, setRedirecting] = useState(false);

  useEffect(() => {
    authService.me().then(setMe).catch(() => undefined);
  }, []);

  async function handleAccept() {
    setSubmitting(true);
    try {
      const updated = await authService.acceptTerms(TERMS_VERSION);
      setRedirecting(true);
      window.location.assign(updated.mustChangePassword ? CHANGE_PASSWORD_PATH : homeFor(updated.role));
    } catch (error) {
      // 409: o termo mudou depois que a página foi aberta (ou front e back com versões diferentes)
      toast.error(getErrorMessage(error));
      if (getErrorStatus(error) === 409) setAgreed(false);
    } finally {
      setSubmitting(false);
    }
  }

  if (!me) return null;

  if (me.termsAccepted) {
    return (
      <div className="flex justify-end">
        <Link href={homeFor(me.role)} className={buttonVariants({ variant: "outline" })}>
          Voltar
        </Link>
      </div>
    );
  }

  const busy = submitting || redirecting;

  return (
    <div className="space-y-4 border-t pt-6">
      <label className="flex items-start gap-3 text-sm">
        <input
          type="checkbox"
          className="mt-0.5 size-4 accent-primary"
          checked={agreed}
          onChange={(event) => setAgreed(event.target.checked)}
          disabled={busy}
        />
        <span>Li e concordo com o termo de uso e a política de privacidade.</span>
      </label>
      <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-between">
        <LogoutButton />
        <Button onClick={handleAccept} disabled={!agreed || busy}>
          {busy ? "Salvando..." : "Aceitar e continuar"}
        </Button>
      </div>
    </div>
  );
}
