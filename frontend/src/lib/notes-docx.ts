import { saveBlob } from "@/lib/download";
import { formatVideoTime } from "@/lib/youtube";
import type { Note } from "@/types/note";

/** Caracteres que o XML do .docx não aceita (o arquivo abriria como corrompido). Mantém tab e quebra de linha. */
const INVALID_XML = /[\x00-\x08\x0B\x0C\x0E-\x1F\uFFFE\uFFFF]/g;

/** Nome de arquivo aceito por Windows, macOS, Android e iOS. */
export function docxFileName(title: string): string {
  const safe = title
    .replace(/[\\/:*?"<>|]/g, " ")
    .replace(INVALID_XML, "")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 100)
    .trim();
  return safe ? `Anotações - ${safe}.docx` : "Anotações.docx";
}

/**
 * Gera o .docx no navegador (D6). Espera as anotações já ordenadas por curso e aula.
 * Curso e aula viram títulos do Word; cada anotação começa pelo momento do vídeo.
 * A biblioteca só é baixada quando alguém exporta.
 */
export async function buildNotesDocx(notes: Note[]): Promise<Blob> {
  const { Document, HeadingLevel, Packer, Paragraph, TextRun } = await import("docx");
  const clean = (text: string) => text.replace(INVALID_XML, "");

  const exportedAt = new Date().toLocaleDateString("pt-BR", { timeZone: "America/Sao_Paulo" });
  const children = [
    new Paragraph({ text: "Minhas anotações", heading: HeadingLevel.TITLE }),
    new Paragraph({
      children: [new TextRun({ text: `Exportado em ${exportedAt}`, color: "595959" })],
      spacing: { after: 240 },
    }),
  ];

  let course = "";
  let lesson = "";
  for (const note of notes) {
    const courseKey = note.courseId ?? note.courseTitle;
    const lessonKey = `${courseKey}/${note.lessonId ?? `${note.moduleTitle}/${note.lessonTitle}`}`;
    if (courseKey !== course) {
      course = courseKey;
      children.push(
        new Paragraph({
          text: clean(note.courseTitle),
          heading: HeadingLevel.HEADING_1,
          keepNext: true,
          spacing: { before: 360, after: 120 },
        }),
      );
    }
    if (lessonKey !== lesson) {
      lesson = lessonKey;
      children.push(
        new Paragraph({
          text: clean(`${note.lessonTitle}${note.lessonId ? "" : " (aula excluída)"}`),
          heading: HeadingLevel.HEADING_2,
          keepNext: true,
          spacing: { before: 240, after: 120 },
        }),
      );
    }
    const lines = clean(note.content.replace(/\r\n?/g, "\n")).trimEnd().split("\n");
    lines.forEach((line, index) => {
      const moment =
        index === 0 && note.positionSeconds !== null
          ? [new TextRun({ text: `[${formatVideoTime(note.positionSeconds)}] `, bold: true })]
          : [];
      children.push(
        new Paragraph({
          children: [...moment, new TextRun(line)],
          spacing: { after: index === lines.length - 1 ? 200 : 40 },
        }),
      );
    });
  }

  const doc = new Document({
    title: "Minhas anotações",
    creator: "impactar",
    styles: { default: { document: { run: { font: "Calibri", size: 24, language: { value: "pt-BR" } } } } },
    sections: [{ children }],
  });
  return Packer.toBlob(doc);
}

export async function downloadNotes(title: string, notes: Note[]): Promise<void> {
  saveBlob(await buildNotesDocx(notes), docxFileName(title));
}
