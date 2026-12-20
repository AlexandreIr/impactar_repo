"use client";

import { useState } from "react";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { toast } from "sonner";
import { z } from "zod";

import { AuthShell } from "@/components/brand/auth-shell";
import { FieldError } from "@/components/field-error";
import { PageHeading } from "@/components/page-heading";
import { PasswordInput } from "@/components/password-input";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { getErrorMessage } from "@/lib/api";
import { CHANGE_PASSWORD_PATH, TERMS_PATH, homeFor, safeNextPath } from "@/lib/auth";
import { authService } from "@/services/auth-service";

const loginSchema = z.object({
  email: z.string().trim().min(1, "Informe o e-mail.").email("E-mail inválido."),
  password: z.string().min(1, "Informe a senha."),
});

type LoginValues = z.infer<typeof loginSchema>;

export default function LoginPage() {
  const [redirecting, setRedirecting] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginValues>({ resolver: zodResolver(loginSchema) });

  async function onSubmit(values: LoginValues) {
    try {
      const me = await authService.login(values.email, values.password);
      setRedirecting(true);

      if (!me.termsAccepted) {
        window.location.assign(TERMS_PATH);
        return;
      }
      if (me.mustChangePassword) {
        window.location.assign(CHANGE_PASSWORD_PATH);
        return;
      }
      const next = safeNextPath(new URLSearchParams(window.location.search).get("next"));
      window.location.assign(next ?? homeFor(me.role));
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  }

  const busy = isSubmitting || redirecting;

  return (
    <AuthShell>
      <Card className="w-full">
        <CardHeader>
          <CardTitle className="text-2xl">
            <PageHeading className="[font-weight:inherit]">Entrar</PageHeading>
          </CardTitle>
          <CardDescription>Entre com o e-mail e a senha recebidos da administração.</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
            <div className="space-y-2">
              <Label htmlFor="email">E-mail</Label>
              <Input
                id="email"
                type="email"
                autoComplete="email"
                aria-invalid={!!errors.email}
                aria-describedby={errors.email ? "email-error" : undefined}
                {...register("email")}
              />
              <FieldError id="email-error" message={errors.email?.message} />
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <Label htmlFor="password">Senha</Label>

              </div>
              <PasswordInput
                id="password"
                autoComplete="current-password"
                aria-invalid={!!errors.password}
                aria-describedby={errors.password ? "password-error" : undefined}
                {...register("password")}
              />
              <FieldError id="password-error" message={errors.password?.message} />
              <Link
                  href="/esqueci-senha"
                  className="inline-flex min-h-10 items-center text-sm text-muted-foreground underline-offset-4 md:min-h-0 hover:text-foreground hover:underline"
              >
                Esqueci minha senha
              </Link>
            </div>
            <Button type="submit" variant="action" className="w-full" disabled={busy}>
              {busy ? "Entrando..." : "Entrar"}
            </Button>
          </form>
        </CardContent>
      </Card>
    </AuthShell>
  );
}
