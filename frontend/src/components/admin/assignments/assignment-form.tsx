"use client";

import { useEffect, useState } from "react";
import { X } from "lucide-react";
import { toast } from "sonner";

import { StudentSearch } from "@/components/admin/assignments/student-search";
import { SchoolPicker } from "@/components/admin/school-picker";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { getErrorMessage } from "@/lib/api";
import { todayInSaoPaulo } from "@/lib/dates";
import { cn } from "@/lib/utils";
import { trailAdminService } from "@/services/trail-admin-service";
import { userService } from "@/services/user-service";
import type { AssignmentInput, AssignmentResult, AssignmentTarget } from "@/types/trail";
import type { DirectorateOption } from "@/types/user";

const TARGETS: { value: AssignmentTarget; label: string }[] = [
  { value: "DIRECTORATE", label: "Diretorias" },
  { value: "SCHOOL", label: "Escolas" },
  { value: "USERS", label: "Alunos" },
];

interface SelectedItem {
  id: string;
  label: string;
}

interface AssignmentFormProps {
  trailId: string;
  onAssigned: () => void;
}

/** Público → obrigatória e prazo → pré-visualizar → confirmar. Qualquer mudança descarta a prévia. */
export function AssignmentForm({ trailId, onAssigned }: AssignmentFormProps) {
  const [target, setTarget] = useState<AssignmentTarget>("DIRECTORATE");
  const [directorates, setDirectorates] = useState<DirectorateOption[] | null>(null);
  const [selected, setSelected] = useState<SelectedItem[]>([]);
  const [mandatory, setMandatory] = useState(true);
  const [dueDate, setDueDate] = useState("");
  const [preview, setPreview] = useState<AssignmentResult | null>(null);
  const [busy, setBusy] = useState<"preview" | "confirm" | null>(null);

  useEffect(() => {
    userService
      .listDirectorates()
      .then(setDirectorates)
      .catch((error) => {
        toast.error(getErrorMessage(error));
        setDirectorates([]);
      });
  }, []);

  function changeTarget(next: AssignmentTarget) {
    setTarget(next);
    setSelected([]);
    setPreview(null);
  }

  function add(item: SelectedItem) {
    setSelected((current) => (current.some((other) => other.id === item.id) ? current : [...current, item]));
    setPreview(null);
  }

  function remove(id: string) {
    setSelected((current) => current.filter((item) => item.id !== id));
    setPreview(null);
  }

  function input(): AssignmentInput {
    return {
      target,
      ids: selected.map((item) => item.id),
      mandatory,
      dueDate: mandatory && dueDate ? dueDate : null,
    };
  }

  async function handlePreview() {
    setBusy("preview");
    try {
      setPreview(await trailAdminService.previewAssignment(trailId, input()));
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setBusy(null);
    }
  }

  async function handleConfirm() {
    setBusy("confirm");
    try {
      const result = await trailAdminService.assign(trailId, input());
      toast.success(`Trilha atribuída a ${result.newEnrollments + result.upgraded} aluno(s).`);
      setSelected([]);
      setPreview(null);
      onAssigned();
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setBusy(null);
    }
  }

  const affected = preview ? preview.newEnrollments + preview.upgraded : 0;

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-base">Nova atribuição</CardTitle>
      </CardHeader>
      <CardContent>
        <fieldset disabled={busy !== null} className="space-y-5">
          <div className="space-y-3">
            <div className="flex gap-2" role="group" aria-label="Atribuir por">
              {TARGETS.map((item) => (
                <Button
                  key={item.value}
                  type="button"
                  variant={target === item.value ? "default" : "outline"}
                  aria-pressed={target === item.value}
                  className="h-10 flex-1 sm:h-8 sm:flex-none"
                  onClick={() => changeTarget(item.value)}
                >
                  {item.label}
                </Button>
              ))}
            </div>

            {target === "DIRECTORATE" && (
              <div className="max-h-56 overflow-y-auto rounded-md border">
                {!directorates && <p className="px-3 py-2 text-sm text-muted-foreground">Carregando...</p>}
                {directorates?.length === 0 && (
                  <p className="px-3 py-2 text-sm text-muted-foreground">
                    Nenhuma diretoria cadastrada. Importe a estrutura primeiro.
                  </p>
                )}
                {directorates?.map((directorate) => (
                  <label
                    key={directorate.id}
                    className="flex min-h-10 cursor-pointer items-center gap-3 px-3 py-2 text-sm hover:bg-muted"
                  >
                    <input
                      type="checkbox"
                      className="size-4 shrink-0 accent-primary"
                      checked={selected.some((item) => item.id === directorate.id)}
                      onChange={(event) =>
                        event.target.checked
                          ? add({ id: directorate.id, label: directorate.name })
                          : remove(directorate.id)
                      }
                    />
                    {directorate.name}
                  </label>
                ))}
              </div>
            )}

            {target === "SCHOOL" && (
              <SchoolPicker
                value={null}
                onChange={(school) =>
                  school && add({ id: school.id, label: `${school.name} (${school.directorateName})` })
                }
              />
            )}

            {target === "USERS" && <StudentSearch onSelect={(user) => add({ id: user.id, label: user.name })} />}

            {target !== "DIRECTORATE" && selected.length > 0 && (
              <ul className="flex flex-wrap gap-2">
                {selected.map((item) => (
                  <li
                    key={item.id}
                    className="flex max-w-full items-center gap-1 rounded-md bg-secondary pl-3 text-sm text-secondary-foreground"
                  >
                    <span className="truncate">{item.label}</span>
                    <Button
                      type="button"
                      size="icon"
                      variant="ghost"
                      className="size-10 sm:size-8"
                      aria-label={`Remover ${item.label}`}
                      onClick={() => remove(item.id)}
                    >
                      <X />
                    </Button>
                  </li>
                ))}
              </ul>
            )}
          </div>

          <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:gap-8">
            <label className="flex min-h-10 cursor-pointer items-center gap-3 text-sm font-medium sm:min-h-8">
              <input
                type="checkbox"
                className="size-4 accent-primary"
                checked={mandatory}
                onChange={(event) => {
                  setMandatory(event.target.checked);
                  setPreview(null);
                }}
              />
              Obrigatória
            </label>
            {mandatory && (
              <div className="space-y-2">
                <Label htmlFor="dueDate">Prazo (opcional)</Label>
                <Input
                  id="dueDate"
                  type="date"
                  className="h-10 sm:h-8 sm:w-44"
                  min={todayInSaoPaulo()}
                  value={dueDate}
                  onChange={(event) => {
                    setDueDate(event.target.value);
                    setPreview(null);
                  }}
                />
              </div>
            )}
          </div>

          {preview && (
            <div className="space-y-3 rounded-md border bg-muted/50 p-4 text-sm" aria-live="polite">
              <dl className="grid grid-cols-2 gap-4 sm:grid-cols-4">
                <Count label="Novos" value={preview.newEnrollments} highlight />
                <Count label="Já matriculados, passam a obrigatória" value={preview.upgraded} highlight />
                <Count label="Já obrigatória" value={preview.alreadyMandatory} />
                <Count label="Ignorados" value={preview.skipped} />
              </dl>
              {preview.alreadyMandatory > 0 && (
                <p className="text-muted-foreground">
                  Quem já tem a trilha como obrigatória não muda e mantém o prazo atual. Para trocar o prazo, remova a
                  atribuição do aluno e atribua de novo.
                </p>
              )}
              {preview.skipped > 0 && (
                <p className="text-muted-foreground">
                  Ignorados: usuários inativos ou que não são alunos
                  {mandatory ? "." : ", e quem já está matriculado."}
                </p>
              )}
              {affected === 0 && <p className="font-medium">Nenhum aluno para atribuir nesta seleção.</p>}
            </div>
          )}

          <div className="flex flex-col gap-2 sm:flex-row sm:justify-end">
            <Button
              type="button"
              variant={preview ? "outline" : "default"}
              className="h-10 sm:h-8"
              onClick={handlePreview}
              disabled={selected.length === 0}
            >
              {busy === "preview" ? "Calculando..." : "Pré-visualizar"}
            </Button>
            {preview && affected > 0 && (
              <Button type="button" className="h-10 sm:h-8" onClick={handleConfirm}>
                {busy === "confirm" ? "Atribuindo..." : `Atribuir a ${affected} aluno(s)`}
              </Button>
            )}
          </div>
        </fieldset>
      </CardContent>
    </Card>
  );
}

function Count({ label, value, highlight = false }: { label: string; value: number; highlight?: boolean }) {
  return (
    <div className="flex flex-col-reverse justify-end">
      <dt className="text-xs text-muted-foreground">{label}</dt>
      <dd className={cn("text-xl font-semibold", highlight && value > 0 && "text-primary")}>{value}</dd>
    </div>
  );
}
