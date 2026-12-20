"use client";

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
import { Textarea } from "@/components/ui/textarea";
import { getErrorMessage } from "@/lib/api";
import { trailAdminService } from "@/services/trail-admin-service";
import type { TrailAdminDetail } from "@/types/trail";

const trailSchema = z.object({
  title: z.string().trim().min(1, "Informe o título da trilha.").max(200, "Máximo de 200 caracteres."),
  thumbnailUrl: z
    .string()
    .trim()
    .max(1000, "Link muito longo.")
    .refine((value) => value === "" || /^https?:\/\//i.test(value), "Use um link http(s)."),
  description: z.string().max(5000, "Máximo de 5000 caracteres."),
  signerName: z.string().trim().max(150, "Máximo de 150 caracteres."),
  signerRole: z.string().trim().max(150, "Máximo de 150 caracteres."),
});

type TrailFormValues = z.infer<typeof trailSchema>;

interface TrailFormDialogProps {
  /** Ausente = criação. */
  trail?: TrailAdminDetail;
  onOpenChange: (open: boolean) => void;
  onSaved: (trail: TrailAdminDetail) => void;
}

export function TrailFormDialog({ trail, onOpenChange, onSaved }: TrailFormDialogProps) {
  const isEdit = !!trail;
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<TrailFormValues>({
    resolver: zodResolver(trailSchema),
    defaultValues: {
      title: trail?.title ?? "",
      thumbnailUrl: trail?.thumbnailUrl ?? "",
      description: trail?.description ?? "",
      signerName: trail?.signerName ?? "",
      signerRole: trail?.signerRole ?? "",
    },
  });

  async function onSubmit(values: TrailFormValues) {
    try {
      const saved = trail
        ? await trailAdminService.update(trail.id, values)
        : await trailAdminService.create(values);
      toast.success(isEdit ? "Trilha atualizada." : "Trilha criada.");
      onSaved(saved);
      onOpenChange(false);
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  }

  return (
    <Dialog open onOpenChange={onOpenChange}>
      <DialogContent className="md:max-w-lg">
        <DialogHeader>
          <DialogTitle>{isEdit ? "Editar trilha" : "Nova trilha"}</DialogTitle>
          <DialogDescription>
            {isEdit ? "Atualize os dados da trilha." : "Depois de criar, escolha os cursos e a ordem."}
          </DialogDescription>
        </DialogHeader>

        <form id="trail-form" onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="space-y-2">
            <Label htmlFor="trail-title">Título</Label>
            <Input
              id="trail-title"
              aria-invalid={!!errors.title}
              aria-describedby={errors.title ? "trail-title-error" : undefined}
              {...register("title")}
            />
            <FieldError id="trail-title-error" message={errors.title?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="trail-thumbnail">Imagem de capa (link, opcional)</Label>
            <Input
              id="trail-thumbnail"
              placeholder="https://..."
              aria-invalid={!!errors.thumbnailUrl}
              aria-describedby={errors.thumbnailUrl ? "trail-thumbnail-error" : undefined}
              {...register("thumbnailUrl")}
            />
            <FieldError id="trail-thumbnail-error" message={errors.thumbnailUrl?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="trail-description">Descrição</Label>
            <Textarea
              id="trail-description"
              rows={5}
              aria-invalid={!!errors.description}
              aria-describedby={errors.description ? "trail-description-error" : undefined}
              {...register("description")}
            />
            <FieldError id="trail-description-error" message={errors.description?.message} />
          </div>
          <fieldset className="space-y-3 rounded-lg border p-3">
            <legend className="px-1 text-sm font-medium">Assinatura do certificado (opcional)</legend>
            <div className="space-y-2">
              <Label htmlFor="signerName">Nome de quem assina</Label>
              <Input
                id="signerName"
                aria-invalid={!!errors.signerName}
                aria-describedby={errors.signerName ? "signerName-error" : undefined}
                {...register("signerName")}
              />
              <FieldError id="signerName-error" message={errors.signerName?.message} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="signerRole">Cargo</Label>
              <Input
                id="signerRole"
                aria-invalid={!!errors.signerRole}
                aria-describedby={errors.signerRole ? "signerRole-error" : undefined}
                {...register("signerRole")}
              />
              <FieldError id="signerRole-error" message={errors.signerRole?.message} />
            </div>
            <p className="text-xs text-muted-foreground">
              Sem nome, o certificado sai sem a linha de assinatura. Certificados já emitidos não mudam.
            </p>
          </fieldset>
        </form>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)} disabled={isSubmitting}>
            Cancelar
          </Button>
          <Button type="submit" form="trail-form" disabled={isSubmitting}>
            {isSubmitting ? "Salvando..." : isEdit ? "Salvar" : "Criar trilha"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
