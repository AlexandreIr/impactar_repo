"use client";

import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { toast } from "sonner";
import { z } from "zod";

import { FieldError } from "@/components/field-error";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { getErrorMessage } from "@/lib/api";
import { todayInSaoPaulo } from "@/lib/dates";
import { inviteService } from "@/services/invite-service";
import { userService } from "@/services/user-service";
import type { CreatedInvite } from "@/types/invite";
import type { DirectorateOption } from "@/types/user";

const inviteSchema = z.object({
  label: z.string().trim().min(1, "Informe o nome do convite.").max(150, "Máximo de 150 caracteres."),
  directorateId: z.string(),
  validUntil: z.string(),
  maxUses: z
    .string()
    .trim()
    .refine((value) => value === "" || (/^\d+$/.test(value) && Number(value) >= 1 && Number(value) <= 100000), {
      message: "Use um número inteiro de 1 a 100.000.",
    }),
  allowedEmailDomain: z
    .string()
    .trim()
    .max(100, "Máximo de 100 caracteres.")
    .regex(/^$|^@?[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+$/, "Domínio inválido. Exemplo: professor.educacao.sp.gov.br"),
});

type InviteFormValues = z.infer<typeof inviteSchema>;

const selectClassName =
  "h-10 w-full rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 sm:h-8";

interface InviteFormDialogProps {
  onOpenChange: (open: boolean) => void;
  onCreated: (created: CreatedInvite) => void;
}

export function InviteFormDialog({ onOpenChange, onCreated }: InviteFormDialogProps) {
  const [directorates, setDirectorates] = useState<DirectorateOption[]>([]);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<InviteFormValues>({
    resolver: zodResolver(inviteSchema),
    defaultValues: { label: "", directorateId: "", validUntil: "", maxUses: "", allowedEmailDomain: "" },
  });

  useEffect(() => {
    userService
      .listDirectorates()
      .then(setDirectorates)
      .catch((error) => toast.error(getErrorMessage(error)));
  }, []);

  async function onSubmit(values: InviteFormValues) {
    try {
      const created = await inviteService.create({
        label: values.label,
        directorateId: values.directorateId || null,
        validUntil: values.validUntil || null,
        maxUses: values.maxUses ? Number(values.maxUses) : null,
        allowedEmailDomain: values.allowedEmailDomain || null,
      });
      onCreated(created);
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  }

  return (
    <Dialog open onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-md">
        <DialogHeader>
          <DialogTitle>Novo convite</DialogTitle>
          <DialogDescription>Quem se cadastra pelo link entra sempre como aluno.</DialogDescription>
        </DialogHeader>

        <form id="invite-form" onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="space-y-2">
            <Label htmlFor="label">Nome interno</Label>
            <Input
              id="label"
              className="h-10 sm:h-8"
              placeholder="Ex.: DE Norte 1 — professores"
              aria-invalid={!!errors.label}
              {...register("label")}
            />
            <p className="text-xs text-muted-foreground">Só a administração vê.</p>
            <FieldError message={errors.label?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="directorateId">Abrangência</Label>
            <select id="directorateId" className={selectClassName} {...register("directorateId")}>
              <option value="">Geral (qualquer escola)</option>
              {directorates.map((directorate) => (
                <option key={directorate.id} value={directorate.id}>
                  {directorate.name}
                </option>
              ))}
            </select>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div className="space-y-2">
              <Label htmlFor="validUntil">Válido até (opcional)</Label>
              <Input
                id="validUntil"
                type="date"
                className="h-10 sm:h-8"
                min={todayInSaoPaulo()}
                {...register("validUntil")}
              />
              <p className="text-xs text-muted-foreground">Vazio: permanente, até ser revogado.</p>
            </div>
            <div className="space-y-2">
              <Label htmlFor="maxUses">Limite de usos (opcional)</Label>
              <Input
                id="maxUses"
                inputMode="numeric"
                className="h-10 sm:h-8"
                aria-invalid={!!errors.maxUses}
                {...register("maxUses")}
              />
              <p className="text-xs text-muted-foreground">Vazio: sem limite.</p>
              <FieldError message={errors.maxUses?.message} />
            </div>
          </div>

          <div className="space-y-2">
            <Label htmlFor="allowedEmailDomain">Domínio de e-mail (opcional)</Label>
            <Input
              id="allowedEmailDomain"
              autoCapitalize="none"
              autoComplete="off"
              className="h-10 sm:h-8"
              placeholder="professor.educacao.sp.gov.br"
              aria-invalid={!!errors.allowedEmailDomain}
              {...register("allowedEmailDomain")}
            />
            <FieldError message={errors.allowedEmailDomain?.message} />
          </div>
        </form>

        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            className="h-10 sm:h-8"
            onClick={() => onOpenChange(false)}
            disabled={isSubmitting}
          >
            Cancelar
          </Button>
          <Button type="submit" form="invite-form" className="h-10 sm:h-8" disabled={isSubmitting}>
            {isSubmitting ? "Gerando..." : "Gerar link"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
