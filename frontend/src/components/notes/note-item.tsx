"use client";

import { useState, type ReactNode } from "react";
import { Pencil, Trash2 } from "lucide-react";
import { toast } from "sonner";

import { ConfirmDialog } from "@/components/confirm-dialog";
import { LinkifiedText } from "@/components/learning/linkified-text";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { getErrorMessage } from "@/lib/api";
import { NOTE_MAX_LENGTH, noteService } from "@/services/note-service";
import type { Note } from "@/types/note";

interface NoteItemProps {
  note: Note;
  /** Momento do vídeo: botão (na aula) ou link (na aba). */
  moment: ReactNode;
  onUpdated: (note: Note) => void;
  onDeleted: (id: string) => void;
}

export function NoteItem({ note, moment, onUpdated, onDeleted }: NoteItemProps) {
  const [draft, setDraft] = useState<string | null>(null); // null = lendo
  const [saving, setSaving] = useState(false);
  const [confirming, setConfirming] = useState(false);

  async function handleSave() {
    if (draft === null) return;
    setSaving(true);
    try {
      onUpdated(await noteService.update(note.id, draft));
      setDraft(null);
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setSaving(false);
    }
  }

  return (
    <li className="space-y-2 py-3 first:pt-0 last:pb-0">
      <div className="flex min-h-10 items-center justify-between gap-2 md:min-h-7">
        <div className="min-w-0 text-sm">{moment}</div>
        {draft === null && (
          <div className="flex shrink-0 gap-1">
            <Button variant="ghost" size="icon-sm" aria-label="Editar anotação" onClick={() => setDraft(note.content)}>
              <Pencil className="size-4" />
            </Button>
            <Button variant="ghost" size="icon-sm" aria-label="Apagar anotação" onClick={() => setConfirming(true)}>
              <Trash2 className="size-4" />
            </Button>
          </div>
        )}
      </div>

      {draft === null ? (
        <LinkifiedText text={note.content} className="wrap-anywhere" />
      ) : (
        <div className="space-y-2">
          <Textarea
            aria-label="Texto da anotação"
            className="max-h-96 min-h-24"
            value={draft}
            maxLength={NOTE_MAX_LENGTH}
            onChange={(event) => setDraft(event.target.value)}
            autoFocus
          />
          <div className="flex gap-2">
            <Button size="sm" onClick={handleSave} disabled={saving || !draft.trim()}>
              {saving ? "Salvando..." : "Salvar"}
            </Button>
            <Button size="sm" variant="outline" onClick={() => setDraft(null)} disabled={saving}>
              Cancelar
            </Button>
          </div>
        </div>
      )}

      {confirming && (
        <ConfirmDialog
          title="Apagar anotação"
          description="A anotação será apagada. Não é possível desfazer."
          confirmLabel="Apagar"
          destructive
          onConfirm={async () => {
            await noteService.remove(note.id);
            onDeleted(note.id);
          }}
          onOpenChange={setConfirming}
        />
      )}
    </li>
  );
}
