"use client";

import { useRef, useState } from "react";
import { Download, FileUp } from "lucide-react";
import { toast } from "sonner";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { getErrorMessage } from "@/lib/api";
import { importService } from "@/services/import-service";
import type { ImportPreview, ImportStatus, ImportType } from "@/types/import";

const STATUS_LABELS: Record<ImportStatus, string> = {
  NEW: "Novo",
  UPDATE: "Atualizar",
  UNCHANGED: "Sem alteração",
  ERROR: "Erro",
};

const STATUS_VARIANTS: Record<ImportStatus, "default" | "secondary" | "outline" | "destructive"> = {
  NEW: "default",
  UPDATE: "secondary",
  UNCHANGED: "outline",
  ERROR: "destructive",
};

const COLUMN_LABELS: Record<string, string> = {
  diretoria: "Diretoria",
  escola: "Escola",
  nome: "Nome",
  email: "E-mail",
  id_funcional: "ID funcional",
  perfil: "Perfil",
};

interface ImportPanelProps {
  type: ImportType;
  /** Texto curto sobre o formato e as regras desta importação. */
  instructions: React.ReactNode;
}

/** Fluxo sem estado no servidor: baixar modelo → pré-visualizar → confirmar (reenvia o mesmo arquivo). */
export function ImportPanel({ type, instructions }: ImportPanelProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<ImportPreview | null>(null);
  const [onlyErrors, setOnlyErrors] = useState(false);
  const [busy, setBusy] = useState<"template" | "preview" | "confirm" | null>(null);

  function selectFile(selected: File | null) {
    setFile(selected);
    setPreview(null);
    setOnlyErrors(false);
  }

  function reset() {
    selectFile(null);
    if (inputRef.current) inputRef.current.value = "";
  }

  async function handleTemplate() {
    setBusy("template");
    try {
      await importService.downloadTemplate(type);
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setBusy(null);
    }
  }

  async function handlePreview() {
    if (!file) return;
    setBusy("preview");
    try {
      const result = await importService.preview(type, file);
      setPreview(result);
      setOnlyErrors(result.summary.errors > 0);
    } catch (error) {
      setPreview(null);
      toast.error(getErrorMessage(error));
    } finally {
      setBusy(null);
    }
  }

  async function handleConfirm() {
    if (!file) return;
    setBusy("confirm");
    try {
      if (type === "organization") {
        const result = await importService.confirmOrganization(file);
        toast.success(
          `Estrutura importada: ${result.directoratesCreated} diretoria(s) e ${result.schoolsCreated} escola(s) criadas.`,
        );
      } else {
        const result = await importService.confirmUsers(file);
        const emails =
          result.emailsQueued > 0
            ? ` ${result.emailsQueued} e-mail(s) de acesso na fila, envio em ~${result.estimatedDays} dia(s).`
            : "";
        toast.success(`Usuários importados: ${result.created} criado(s), ${result.updated} atualizado(s).${emails}`, {
          duration: 10000,
        });
      }
      reset();
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setBusy(null);
    }
  }

  const summary = preview?.summary;
  const rows = preview ? (onlyErrors ? preview.rows.filter((row) => row.status === "ERROR") : preview.rows) : [];
  const hasChanges = !!summary && summary.created + summary.updated > 0;
  const canConfirm = !!summary && summary.errors === 0 && hasChanges && busy === null;

  return (
    <div className="space-y-6">
      <div className="space-y-3 rounded-md border p-4 text-sm text-muted-foreground">{instructions}</div>

      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <Button variant="outline" onClick={handleTemplate} disabled={busy !== null}>
          <Download />
          {busy === "template" ? "Baixando..." : "Baixar modelo"}
        </Button>
        <input
          ref={inputRef}
          type="file"
          accept=".csv,text/csv"
          className="w-full min-w-0 text-sm file:mr-3 file:min-h-10 file:rounded-md file:border file:bg-background file:px-3 file:py-1.5 file:text-sm sm:w-auto md:file:min-h-0"
          onChange={(event) => selectFile(event.target.files?.[0] ?? null)}
          disabled={busy !== null}
        />
        <Button onClick={handlePreview} disabled={!file || busy !== null}>
          <FileUp />
          {busy === "preview" ? "Validando..." : "Pré-visualizar"}
        </Button>
      </div>

      {summary && preview && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-2 text-sm">
            <span className="font-medium">{summary.total} linha(s):</span>
            <Badge variant="default">{summary.created} novo(s)</Badge>
            <Badge variant="secondary">{summary.updated} a atualizar</Badge>
            <Badge variant="outline">{summary.unchanged} sem alteração</Badge>
            <Badge variant="destructive">{summary.errors} erro(s)</Badge>
            <label className="flex min-h-10 items-center gap-2 sm:ml-auto">
              <input
                type="checkbox"
                className="size-4 accent-primary"
                checked={onlyErrors}
                onChange={(event) => setOnlyErrors(event.target.checked)}
              />
              Só erros
            </label>
          </div>

          {summary.errors > 0 && (
            <p className="rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
              Nada será gravado enquanto houver erros. Corrija a planilha e pré-visualize de novo.
            </p>
          )}
          {summary.errors === 0 && !hasChanges && (
            <p className="rounded-md bg-muted px-3 py-2 text-sm text-muted-foreground">
              Tudo já está cadastrado. Não há nada para importar.
            </p>
          )}

          <div className="max-h-[60vh] overflow-auto rounded-md border">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="sticky left-0 w-16 bg-background">Linha</TableHead>
                  <TableHead>Situação</TableHead>
                  {preview.columns.map((column) => (
                    <TableHead key={column}>{COLUMN_LABELS[column] ?? column}</TableHead>
                  ))}
                  <TableHead>Detalhe</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {rows.map((row) => (
                  <TableRow key={row.line}>
                    <TableCell className="sticky left-0 bg-background text-muted-foreground">{row.line}</TableCell>
                    <TableCell>
                      <Badge variant={STATUS_VARIANTS[row.status]}>{STATUS_LABELS[row.status]}</Badge>
                    </TableCell>
                    {preview.columns.map((column) => (
                      <TableCell key={column}>{row.values[column] || "—"}</TableCell>
                    ))}
                    <TableCell className={row.status === "ERROR" ? "text-destructive" : "text-muted-foreground"}>
                      {row.message}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          <div className="flex flex-col-reverse gap-3 sm:flex-row sm:items-center sm:justify-end">
            {type === "users" && summary.created > 0 && summary.errors === 0 && (
              <p className="text-sm text-muted-foreground sm:mr-auto">
                {summary.created} novo(s) usuário(s) receberão o e-mail de acesso, respeitando o limite diário de envio.
              </p>
            )}
            <Button variant="outline" onClick={reset} disabled={busy !== null}>
              Cancelar
            </Button>
            <Button onClick={handleConfirm} disabled={!canConfirm}>
              {busy === "confirm" ? "Importando..." : "Confirmar importação"}
            </Button>
          </div>
        </div>
      )}
    </div>
  );
}
