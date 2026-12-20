import type { Metadata } from "next";

import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { PRIVACY_UPDATED_AT, PrivacyContent } from "@/content/politica-de-privacidade";

export const metadata: Metadata = {
  title: "Política de privacidade",
};

/** Pública: legível sem login (link no rodapé). */
export default function PrivacyPage() {
  return (
    <main className="grow bg-muted/40 px-4 py-10">
      <Card className="mx-auto w-full max-w-2xl">
        <CardHeader>
          <CardTitle className="text-2xl">
            <h1 className="[font-weight:inherit]">Política de privacidade</h1>
          </CardTitle>
          <CardDescription>Atualizada em {PRIVACY_UPDATED_AT}.</CardDescription>
        </CardHeader>
        <CardContent>
          <PrivacyContent />
        </CardContent>
      </Card>
    </main>
  );
}
