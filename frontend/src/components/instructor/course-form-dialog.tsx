"use client";

import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { toast } from "sonner";
import { z } from "zod";

import { FieldError } from "@/components/field-error";
import { PrerequisitePicker } from "@/components/instructor/prerequisite-picker";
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
import { authService } from "@/services/auth-service";
import { instructorService } from "@/services/instructor-service";
import type { CourseDetail, CoursePrerequisite, PrerequisiteOption } from "@/types/course";

const courseSchema = z.object({
  title: z.string().trim().min(1, "Informe o título do curso.").max(200, "Máximo de 200 caracteres."),
  workloadHours: z
    .number({ message: "Informe a carga horária." })
    .int("Use um número inteiro de horas.")
    .min(1, "A carga horária deve ser de pelo menos 1 hora.")
    .max(1000, "A carga horária deve ser de no máximo 1000 horas."),
  thumbnailUrl: z
    .string()
    .trim()
    .max(1000, "Link muito longo.")
    .refine((value) => value === "" || /^https?:\/\//i.test(value), "Use um link http(s)."),
  description: z.string().max(5000, "Máximo de 5000 caracteres."),
  signerName: z.string().trim().max(150, "Máximo de 150 caracteres."),
  signerRole: z.string().trim().max(150, "Máximo de 150 caracteres."),
});

type CourseFormValues = z.infer<typeof courseSchema>;

interface CourseFormDialogProps {
  /** Ausente = criação. */
  course?: CourseDetail;
  onOpenChange: (open: boolean) => void;
  onSaved: (course: CourseDetail) => void;
}

export function CourseFormDialog({ course, onOpenChange, onSaved }: CourseFormDialogProps) {
  const isEdit = !!course;
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<CourseFormValues>({
    resolver: zodResolver(courseSchema),
    defaultValues: {
      title: course?.title ?? "",
      workloadHours: course?.workloadHours ?? undefined,
      thumbnailUrl: course?.thumbnailUrl ?? "",
      description: course?.description ?? "",
      signerName: course?.signerName ?? "",
      signerRole: course?.signerRole ?? "",
    },
  });

  // Signatário: só o admin define (o servidor ignora o campo vindo de instrutor)
  const [isAdmin, setIsAdmin] = useState(false);
  useEffect(() => {
    authService
      .me()
      .then((me) => setIsAdmin(me.role === "ADMIN"))
      .catch(() => undefined);
  }, []);

  // Pré-requisitos: null = carregando ou falhou; nesse caso, salvar o curso não mexe neles
  const courseId = course?.id;
  const [options, setOptions] = useState<PrerequisiteOption[]>([]);
  const [prerequisites, setPrerequisites] = useState<CoursePrerequisite[] | null>(null);
  const [prerequisitesChanged, setPrerequisitesChanged] = useState(false);
  useEffect(() => {
    let cancelled = false;
    Promise.all([
      instructorService.prerequisiteOptions(),
      courseId ? instructorService.listPrerequisites(courseId) : Promise.resolve([]),
    ])
      .then(([published, current]) => {
        if (cancelled) return;
        setOptions(published.filter((option) => option.id !== courseId));
        setPrerequisites(current);
      })
      .catch((error) => {
        if (!cancelled) toast.error(getErrorMessage(error));
      });
    return () => {
      cancelled = true;
    };
  }, [courseId]);

  async function savePrerequisites(id: string) {
    if (!prerequisites || !prerequisitesChanged) return;
    await instructorService.setPrerequisites(
      id,
      prerequisites.map((item) => item.id),
    );
    setPrerequisitesChanged(false);
  }

  async function onSubmit(values: CourseFormValues) {
    try {
      let saved: CourseDetail;
      if (course) {
        // Antes dos dados: se formar um ciclo, nada é salvo e o formulário continua aberto
        await savePrerequisites(course.id);
        saved = await instructorService.updateCourse(course.id, values);
      } else {
        saved = await instructorService.createCourse(values);
        // O curso já existe: um erro aqui não pode manter o formulário aberto e criar outro igual
        await savePrerequisites(saved.id).catch((error) =>
          toast.error(`O curso foi criado sem os pré-requisitos. ${getErrorMessage(error)}`),
        );
      }
      toast.success(isEdit ? "Curso atualizado." : "Curso criado.");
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
          <DialogTitle>{isEdit ? "Editar curso" : "Novo curso"}</DialogTitle>
          <DialogDescription>
            {isEdit ? "Atualize os dados do curso." : "Depois de criar, adicione módulos e aulas."}
          </DialogDescription>
        </DialogHeader>

        <form id="course-form" onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="space-y-2">
            <Label htmlFor="title">Título</Label>
            <Input
              id="title"
              aria-invalid={!!errors.title}
              aria-describedby={errors.title ? "title-error" : undefined}
              {...register("title")}
            />
            <FieldError id="title-error" message={errors.title?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="workloadHours">Carga horária (horas)</Label>
            <Input
              id="workloadHours"
              type="number"
              min={1}
              max={1000}
              className="w-32"
              aria-invalid={!!errors.workloadHours}
              aria-describedby={errors.workloadHours ? "workloadHours-error" : undefined}
              {...register("workloadHours", { valueAsNumber: true })}
            />
            <p className="text-xs text-muted-foreground">Aparece no certificado.</p>
            <FieldError id="workloadHours-error" message={errors.workloadHours?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="thumbnailUrl">Imagem de capa (link, opcional)</Label>
            <Input
              id="thumbnailUrl"
              placeholder="https://..."
              aria-invalid={!!errors.thumbnailUrl}
              aria-describedby={errors.thumbnailUrl ? "thumbnailUrl-error" : undefined}
              {...register("thumbnailUrl")}
            />
            <FieldError id="thumbnailUrl-error" message={errors.thumbnailUrl?.message} />
          </div>

          <div className="space-y-2">
            <Label htmlFor="description">Descrição</Label>
            <Textarea
              id="description"
              rows={5}
              aria-invalid={!!errors.description}
              aria-describedby={errors.description ? "description-error" : undefined}
              {...register("description")}
            />
            <FieldError id="description-error" message={errors.description?.message} />
          </div>

          {prerequisites && (
            <div className="space-y-2">
              <Label htmlFor="prerequisites">Pré-requisitos (opcional)</Label>
              <PrerequisitePicker
                id="prerequisites"
                options={options}
                value={prerequisites}
                onChange={(next) => {
                  setPrerequisites(next);
                  setPrerequisitesChanged(true);
                }}
              />
              <p className="text-xs text-muted-foreground">
                O aluno só acessa este curso depois de concluir todos eles. Quem já concluiu este curso não é bloqueado.
              </p>
            </div>
          )}

          {isAdmin && (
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
          )}
        </form>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)} disabled={isSubmitting}>
            Cancelar
          </Button>
          <Button type="submit" form="course-form" disabled={isSubmitting}>
            {isSubmitting ? "Salvando..." : isEdit ? "Salvar" : "Criar curso"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
