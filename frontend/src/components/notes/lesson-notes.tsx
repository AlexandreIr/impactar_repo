"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { PlayCircle } from "lucide-react";
import { toast } from "sonner";

import { ExportNotesButton } from "@/components/notes/export-notes-button";
import { NoteItem } from "@/components/notes/note-item";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Textarea } from "@/components/ui/textarea";
import { getErrorMessage } from "@/lib/api";
import { formatVideoTime } from "@/lib/youtube";
import { NOTE_MAX_LENGTH, noteService } from "@/services/note-service";
import type { Note } from "@/types/note";

interface LessonNotesProps {
  lessonId: string;
  lessonTitle: string;
  /** Segundo atual do vídeo; null = aula sem vídeo. */
  getPosition: () => number | null;
  onSeek: (seconds: number) => void;
}

/** Ordem do vídeo; no mesmo segundo, a mais antiga primeiro. */
function byPosition(a: Note, b: Note) {
  return (a.positionSeconds ?? -1) - (b.positionSeconds ?? -1) || a.createdAt.localeCompare(b.createdAt);
}

/**
 * Anotações da aula (S4-04). O momento do vídeo é guardado quando a pessoa começa a escrever,
 * não quando salva. Use key={lesson.id} para recriar ao trocar de aula.
 */
export function LessonNotes({ lessonId, lessonTitle, getPosition, onSeek }: LessonNotesProps) {
  const [notes, setNotes] = useState<Note[] | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [draft, setDraft] = useState("");
  const [position, setPosition] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);
  /** Rascunho ainda não enviado (para a saída da página). */
  const unsentRef = useRef<{ text: string; position: number | null } | null>(null);

  useEffect(() => {
    let cancelled = false;
    noteService
      .listByLesson(lessonId)
      .then((data) => {
        if (!cancelled) setNotes(data);
      })
      .catch(() => {
        if (!cancelled) setLoadFailed(true);
      });
    return () => {
      cancelled = true;
    };
  }, [lessonId, reloadKey]);

  // Sair da aula com texto no campo: salva em vez de perder. Fechar a aba: o navegador pergunta antes.
  useEffect(() => {
    const onBeforeUnload = (event: BeforeUnloadEvent) => {
      if (unsentRef.current) event.preventDefault();
    };
    window.addEventListener("beforeunload", onBeforeUnload);
    return () => {
      window.removeEventListener("beforeunload", onBeforeUnload);
      const unsent = unsentRef.current;
      if (!unsent) return;
      unsentRef.current = null;
      noteService
        .create(lessonId, unsent.text, unsent.position)
        .then(() => toast.success("Sua anotação foi salva."))
        .catch(() => toast.error("Não foi possível salvar a anotação que você estava escrevendo."));
    };
  }, [lessonId]);

  function handleChange(text: string) {
    const moment = draft.trim() ? position : getPosition();
    setDraft(text);
    setPosition(moment);
    unsentRef.current = text.trim() ? { text, position: moment } : null;
  }

  async function handleSave() {
    const unsent = unsentRef.current;
    if (!unsent) return;
    unsentRef.current = null; // a saída da página não pode enviar de novo
    setSaving(true);
    try {
      const created = await noteService.create(lessonId, unsent.text, unsent.position);
      setNotes((current) => [...(current ?? []), created].sort(byPosition));
      setDraft("");
    } catch (error) {
      unsentRef.current = unsent;
      toast.error(getErrorMessage(error));
    } finally {
      setSaving(false);
    }
  }

  return (
    <Card>
      <CardHeader className="flex flex-wrap items-center justify-between gap-2">
        <CardTitle className="text-base">Minhas anotações</CardTitle>
        {notes && notes.length > 0 && <ExportNotesButton title={lessonTitle} notes={notes} />}
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="space-y-2">
          <Textarea
            aria-label="Nova anotação"
            className="max-h-96 min-h-20"
            placeholder="Escreva uma anotação sobre este momento da aula"
            value={draft}
            maxLength={NOTE_MAX_LENGTH}
            disabled={saving}
            onChange={(event) => handleChange(event.target.value)}
          />
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-xs text-muted-foreground">
              {draft.trim() && position !== null
                ? `Momento do vídeo: ${formatVideoTime(position)}`
                : "Só você vê suas anotações."}
            </p>
            <Button size="sm" onClick={handleSave} disabled={saving || !draft.trim()}>
              {saving ? "Salvando..." : "Salvar anotação"}
            </Button>
          </div>
        </div>

        {loadFailed ? (
          <div className="flex flex-wrap items-center gap-3 text-sm text-muted-foreground">
            <p>Não foi possível carregar suas anotações.</p>
            <Button
              variant="outline"
              size="sm"
              onClick={() => {
                setLoadFailed(false);
                setReloadKey((key) => key + 1);
              }}
            >
              Tentar de novo
            </Button>
          </div>
        ) : (
          notes &&
          notes.length > 0 && (
            <ul className="divide-y border-t pt-3">
              {notes.map((note) => (
                <NoteItem
                  key={note.id}
                  note={note}
                  moment={
                    note.positionSeconds !== null && (
                      <Button
                        variant="secondary"
                        size="sm"
                        aria-label={`Ir para ${formatVideoTime(note.positionSeconds)} do vídeo`}
                        onClick={() => onSeek(note.positionSeconds ?? 0)}
                      >
                        <PlayCircle className="size-4" /> {formatVideoTime(note.positionSeconds)}
                      </Button>
                    )
                  }
                  onUpdated={(updated) =>
                    setNotes((current) => current?.map((item) => (item.id === updated.id ? updated : item)) ?? null)
                  }
                  onDeleted={(id) => setNotes((current) => current?.filter((item) => item.id !== id) ?? null)}
                />
              ))}
            </ul>
          )
        )}

        <Link href="/anotacoes" className="inline-flex min-h-10 items-center text-sm text-primary hover:underline md:min-h-0">
          Ver todas as minhas anotações
        </Link>
      </CardContent>
    </Card>
  );
}
