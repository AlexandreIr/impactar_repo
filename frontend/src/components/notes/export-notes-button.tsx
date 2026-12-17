"use client";

import { useState } from "react";
import { Download } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { downloadNotes } from "@/lib/notes-docx";
import type { Note } from "@/types/note";

/** title entra no nome do arquivo. */
export function ExportNotesButton({ title, notes, className }: { title: string; notes: Note[]; className?: string }) {
  const [pending, setPending] = useState(false);

  async function handleClick() {
    setPending(true);
    try {
      await downloadNotes(title, notes);
    } catch {
      toast.error("Não foi possível gerar o arquivo. Tente novamente.");
    } finally {
      setPending(false);
    }
  }

  return (
    <Button
      variant="outline"
      size="sm"
      className={className}
      onClick={handleClick}
      disabled={pending || notes.length === 0}
    >
      <Download className="size-4" /> {pending ? "Gerando..." : "Baixar .docx"}
    </Button>
  );
}
