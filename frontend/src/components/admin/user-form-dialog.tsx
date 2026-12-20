"use client";

import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { toast } from "sonner";
import { z } from "zod";

import { SchoolPicker } from "@/components/admin/school-picker";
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
import { NativeSelect } from "@/components/ui/native-select";
import { getErrorMessage } from "@/lib/api";
import { ROLE_LABELS, ROLES } from "@/lib/roles";
import { userService } from "@/services/user-service";
import type { SchoolOption, UserSummary } from "@/types/user";

const userSchema = z.object({
  name: z
    .string()
    .trim()
    .min(3, "Informe o nome completo.")
    .max(150, "O nome deve ter no máximo 150 caracteres."),
  email: z.string().trim().min(1, "Informe o e-mail.").email("E-mail inválido.").max(255, "E-mail muito longo."),
  role: z.enum(["ADMIN", "INSTRUCTOR", "STUDENT"]),
  active: z.boolean(),
  // Mesmo formato da importação CSV; vazio = sem ID funcional
  functionalId: z
    .string()
    .trim()
    .max(30, "ID funcional com mais de 30 caracteres.")
    .regex(/^[0-9A-Za-z./-]*$/, "Use letras, números, ponto, barra ou hífen."),
});

type UserFormValues = z.infer<typeof userSchema>;

interface UserFormDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** Ausente = criação. */
  user?: UserSummary;
  onSaved: () => void;
}

export function UserFormDialog({ open, onOpenChange, user, onSaved }: UserFormDialogProps) {
  const isEdit = !!user;
  const [school, setSchool] = useState<SchoolOption | null>(
    user?.schoolId
      ? { id: user.schoolId, name: user.schoolName ?? "", directorateName: user.directorateName ?? "" }
      : null,
  );
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<UserFormValues>({
    resolver: zodResolver(userSchema),
    defaultValues: {
      name: user?.name ?? "",
      email: user?.email ?? "",
      role: user?.role ?? "STUDENT",
      active: user?.active ?? true,
      functionalId: user?.functionalId ?? "",
    },
  });

  async function onSubmit(values: UserFormValues) {
    try {
      const functionalId = values.functionalId || null;
      const schoolId = school?.id ?? null;
      if (user) {
        await userService.update(user.id, {
          name: values.name,
          role: values.role,
          active: values.active,
          functionalId,
          schoolId,
        });
        toast.success("Usuário atualizado.");
      } else {
        await userService.create({ name: values.name, email: values.email, role: values.role, functionalId, schoolId });
        toast.success(`Usuário criado. O e-mail de acesso para ${values.email} entrou na fila de envio.`);
      }
      onSaved();
      onOpenChange(false);
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="md:max-w-md">
        <DialogHeader>
          <DialogTitle>{isEdit ? "Editar usuário" : "Novo usuário"}</DialogTitle>
          <DialogDescription>
            {isEdit
              ? "O e-mail é o login e não pode ser alterado."
              : "Uma senha provisória será gerada e enviada para o e-mail informado."}
          </DialogDescription>
        </DialogHeader>

        <form id="user-form" onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="space-y-2">
            <Label htmlFor="name">Nome completo</Label>
            <Input
              id="name"
              autoComplete="off"
              aria-invalid={!!errors.name}
              aria-describedby={errors.name ? "name-error" : undefined}
              {...register("name")}
            />
            <FieldError id="name-error" message={errors.name?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="email">E-mail</Label>
            <Input
              id="email"
              type="email"
              autoComplete="off"
              readOnly={isEdit}
              className={isEdit ? "bg-muted" : undefined}
              aria-invalid={!!errors.email}
              aria-describedby={errors.email ? "email-error" : undefined}
              {...register("email")}
            />
            <FieldError id="email-error" message={errors.email?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="role">Perfil</Label>
            <NativeSelect id="role" {...register("role")}>
              {ROLES.map((role) => (
                <option key={role} value={role}>
                  {ROLE_LABELS[role]}
                </option>
              ))}
            </NativeSelect>
          </div>

          <div className="space-y-2">
            <Label htmlFor="functionalId">ID funcional (opcional)</Label>
            <Input
              id="functionalId"
              autoComplete="off"
              aria-invalid={!!errors.functionalId}
              aria-describedby={errors.functionalId ? "functionalId-error" : undefined}
              {...register("functionalId")}
            />
            <FieldError id="functionalId-error" message={errors.functionalId?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="school">Escola (opcional)</Label>
            <SchoolPicker id="school" value={school} onChange={setSchool} disabled={isSubmitting} />
          </div>

          {isEdit && (
            <label className="flex items-center gap-2 text-sm">
              <input type="checkbox" className="size-4 accent-primary" {...register("active")} />
              Usuário ativo
            </label>
          )}
        </form>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)} disabled={isSubmitting}>
            Cancelar
          </Button>
          <Button type="submit" form="user-form" disabled={isSubmitting}>
            {isSubmitting ? "Salvando..." : isEdit ? "Salvar" : "Criar e enviar acesso"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
