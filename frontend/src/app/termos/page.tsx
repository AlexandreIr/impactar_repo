import type { Metadata } from "next";

import { AcceptTermsForm } from "@/components/terms/accept-terms-form";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { TERMS_UPDATED_AT, TERMS_VERSION, TermsContent } from "@/content/termo-de-uso";

export const metadata: Metadata = {
  title: "Termo de uso e privacidade",
};

/** Texto renderizado no servidor; o aceite (quando pendente) é o único trecho client-side. */
export default function TermsPage() {
  return (
    <main className="grow bg-muted/40 px-4 py-10">
      <Card className="mx-auto w-full max-w-2xl">
        <CardHeader>
          <CardTitle className="text-2xl">
            <h1 className="[font-weight:inherit]">Termo de uso e privacidade</h1>
          </CardTitle>
          <CardDescription>
            Versão {TERMS_VERSION} · atualizado em {TERMS_UPDATED_AT}. Leia com atenção antes de continuar.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-6">
          <TermsContent />
          <AcceptTermsForm />
        </CardContent>
      </Card>
    </main>
  );
}
