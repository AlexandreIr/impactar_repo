"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { MailCheck, ShieldX } from "lucide-react";
import { toast } from "sonner";
import { z } from "zod";

import { SchoolPicker } from "@/components/admin/school-picker";
import { AuthShell } from "@/components/brand/auth-shell";
import { FieldError } from "@/components/field-error";
import { PageHeading } from "@/components/page-heading";
import { PasswordInput } from "@/components/password-input";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { getErrorMessage, getErrorStatus } from "@/lib/api";
import { LOGIN_PATH } from "@/lib/auth";
import { inviteService } from "@/services/invite-service";
import type { PublicInvite } from "@/types/invite";
import type { SchoolOption } from "@/types/user";

const signupSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(3, "Informe o nome completo.")
      .max(150, "O nome deve ter no máximo 150 caracteres."),
    email: z.string().trim().min(1, "Informe o e-mail.").email("E-mail inválido.").max(255, "E-mail muito longo."),
    functionalId: z
      .string()
      .trim()
      .max(30, "ID funcional com mais de 30 caracteres.")
      .regex(/^[0-9A-Za-z./-]*$/, "Use letras, números, ponto, barra ou hífen."),
    password: z
      .string()
      .min(8, "A senha deve ter pelo menos 8 caracteres.")
      .max(72, "A senha deve ter no máximo 72 caracteres."),
    confirmPassword: z.string().min(1, "Confirme a senha."),
  })
  .refine((values) => values.password === values.confirmPassword, {
    message: "As senhas não conferem.",
    path: ["confirmPassword"],
  });

type SignupValues = z.infer<typeof signupSchema>;
type PageState = "checking" | "invalid" | "unavailable" | "form" | "sent";

export default function InviteSignupPage() {
  const { token } = useParams<{ token: string }>();
  const [state, setState] = useState<PageState>("checking");
  const [invite, setInvite] = useState<PublicInvite | null>(null);
  const [school, setSchool] = useState<SchoolOption | null>(null);
  const [schoolError, setSchoolError] = useState<string>();
  const [attempt, setAttempt] = useState(0);
  const {
    register,
    handleSubmit,
    setError,
    getValues,
    formState: { errors, isSubmitting },
  } = useForm<SignupValues>({
    resolver: zodResolver(signupSchema),
    defaultValues: { name: "", email: "", functionalId: "", password: "", confirmPassword: "" },
  });

  useEffect(() => {
    let cancelled = false;
    inviteService
      .get(token)
      .then((data) => {
        if (cancelled) return;
        setInvite(data);
        setState("form");
      })
      .catch((error) => {
        // Só o 404 significa convite inválido; servidor fora do ar ou limite de consultas pede nova tentativa
        if (!cancelled) setState(getErrorStatus(error) === 404 ? "invalid" : "unavailable");
      });
    return () => {
      cancelled = true;
    };
  }, [token, attempt]);

  const searchSchools = useCallback((term: string) => inviteService.searchSchools(token, term), [token]);

  function validateSchool() {
    setSchoolError(school ? undefined : "Selecione a escola.");
  }

  async function onSubmit(values: SignupValues) {
    if (!school) return;
    const domain = invite?.allowedEmailDomain;
    if (domain && !values.email.toLowerCase().endsWith(`@${domain}`)) {
      setError("email", { message: `Use o seu e-mail @${domain}.` }, { shouldFocus: true });
      return;
    }
    try {
      await inviteService.signup(token, {
        name: values.name,
        email: values.email,
        functionalId: values.functionalId || null,
        schoolId: school.id,
        password: values.password,
      });
      setState("sent");
    } catch (error) {
      if (getErrorStatus(error) === 404) setState("invalid");
      else toast.error(getErrorMessage(error));
    }
  }

  return (
    <AuthShell>
      <Card className="w-full">
        {state === "checking" && (
          <CardContent className="py-10 text-center text-sm text-muted-foreground">Verificando convite...</CardContent>
        )}

        {state === "invalid" && (
          <CardHeader>
            <ShieldX className="size-8 text-destructive" />
            <CardTitle className="text-2xl">
              <PageHeading className="[font-weight:inherit]">Convite inválido ou expirado</PageHeading>
            </CardTitle>
            <CardDescription>Peça um novo link a quem enviou o convite.</CardDescription>
          </CardHeader>
        )}

        {state === "unavailable" && (
          <>
            <CardHeader>
              <CardTitle className="text-2xl">
                <PageHeading className="[font-weight:inherit]">Não foi possível abrir o convite</PageHeading>
              </CardTitle>
              <CardDescription>O servidor não respondeu. Aguarde um minuto e tente de novo.</CardDescription>
            </CardHeader>
            <CardContent>
              <Button
                className="h-10 w-full"
                onClick={() => {
                  setState("checking");
                  setAttempt((current) => current + 1);
                }}
              >
                Tentar de novo
              </Button>
            </CardContent>
          </>
        )}

        {state === "sent" && (
          <>
            <CardHeader>
              <MailCheck className="size-8 text-primary" />
              <CardTitle className="text-2xl">
                <PageHeading className="[font-weight:inherit]">Confirme o seu e-mail</PageHeading>
              </CardTitle>
              <CardDescription className="wrap-anywhere">
                Enviamos um link para <strong>{getValues("email")}</strong>. Abra o e-mail e confirme em até{" "}
                <strong>24 horas</strong> para criar a sua conta.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-3 text-sm text-muted-foreground">
              <p>Não chegou em alguns minutos? Confira a caixa de spam ou revise o endereço.</p>
              <Button variant="outline" className="h-10 w-full" onClick={() => setState("form")}>
                Revisar e enviar de novo
              </Button>
            </CardContent>
          </>
        )}

        {state === "form" && (
          <>
            <CardHeader>
              <CardTitle className="text-2xl">
                <PageHeading className="[font-weight:inherit]">Criar conta</PageHeading>
              </CardTitle>
              <CardDescription>
                {invite?.directorateName
                  ? `Cadastro de professores da diretoria de ensino ${invite.directorateName}.`
                  : "Cadastro de professores na plataforma."}
              </CardDescription>
            </CardHeader>
            <CardContent>
              <form
                onSubmit={(event) => {
                  validateSchool();
                  void handleSubmit(onSubmit)(event);
                }}
                className="space-y-4"
                noValidate
              >
                <div className="space-y-2">
                  <Label htmlFor="name">Nome completo</Label>
                  <Input
                    id="name"
                    autoComplete="name"
                    className="h-10"
                    aria-invalid={!!errors.name}
                    aria-describedby={errors.name ? "name-error" : undefined}
                    {...register("name")}
                  />
                  <p className="text-xs text-muted-foreground">É o nome impresso nos certificados.</p>
                  <FieldError id="name-error" message={errors.name?.message} />
                </div>

                <div className="space-y-2">
                  <Label htmlFor="email">E-mail</Label>
                  <Input
                    id="email"
                    type="email"
                    autoComplete="email"
                    className="h-10"
                    placeholder={invite?.allowedEmailDomain ? `nome@${invite.allowedEmailDomain}` : undefined}
                    aria-invalid={!!errors.email}
                    aria-describedby={errors.email ? "email-error" : undefined}
                    {...register("email")}
                  />
                  {invite?.allowedEmailDomain && (
                    <p className="text-xs wrap-anywhere text-muted-foreground">
                      Este convite só aceita e-mails @{invite.allowedEmailDomain}.
                    </p>
                  )}
                  <FieldError id="email-error" message={errors.email?.message} />
                </div>

                <div className="space-y-2">
                  <Label htmlFor="functionalId">ID funcional (opcional)</Label>
                  <Input
                    id="functionalId"
                    autoComplete="off"
                    className="h-10"
                    aria-invalid={!!errors.functionalId}
                    aria-describedby={errors.functionalId ? "functionalId-error" : undefined}
                    {...register("functionalId")}
                  />
                  <FieldError id="functionalId-error" message={errors.functionalId?.message} />
                </div>

                <div className="space-y-2">
                  <Label htmlFor="school">Escola</Label>
                  <SchoolPicker
                    id="school"
                    value={school}
                    onChange={(next) => {
                      setSchool(next);
                      if (next) setSchoolError(undefined);
                    }}
                    search={searchSchools}
                    placeholder={invite?.directorateName ? "Buscar escola" : "Buscar escola ou diretoria"}
                    disabled={isSubmitting}
                    aria-invalid={!!schoolError}
                    aria-describedby={schoolError ? "school-error" : undefined}
                  />
                  <FieldError id="school-error" message={schoolError} />
                </div>

                <div className="space-y-2">
                  <Label htmlFor="password">Senha</Label>
                  <PasswordInput
                    id="password"
                    autoComplete="new-password"
                    className="h-10"
                    aria-invalid={!!errors.password}
                    aria-describedby={errors.password ? "password-error" : undefined}
                    {...register("password")}
                  />
                  <FieldError id="password-error" message={errors.password?.message} />
                </div>

                <div className="space-y-2">
                  <Label htmlFor="confirmPassword">Confirme a senha</Label>
                  <PasswordInput
                    id="confirmPassword"
                    autoComplete="new-password"
                    className="h-10"
                    aria-invalid={!!errors.confirmPassword}
                    aria-describedby={errors.confirmPassword ? "confirmPassword-error" : undefined}
                    {...register("confirmPassword")}
                  />
                  <FieldError id="confirmPassword-error" message={errors.confirmPassword?.message} />
                </div>

                <Button type="submit" variant="action" className="h-10 w-full" disabled={isSubmitting}>
                  {isSubmitting ? "Enviando..." : "Criar conta"}
                </Button>
                <Link
                  href={LOGIN_PATH}
                  className="flex min-h-10 items-center justify-center text-sm text-muted-foreground hover:text-foreground hover:underline"
                >
                  Já tenho conta
                </Link>
              </form>
            </CardContent>
          </>
        )}
      </Card>
    </AuthShell>
  );
}
