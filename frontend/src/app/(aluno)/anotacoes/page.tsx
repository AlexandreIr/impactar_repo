"use client";

import { useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { NotebookPen, PlayCircle } from "lucide-react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { StudentAreaTabs } from "@/components/learning/student-area-tabs";
import { ExportNotesButton } from "@/components/notes/export-notes-button";
import { NoteItem } from "@/components/notes/note-item";
import { PageHeading } from "@/components/page-heading";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { getErrorMessage } from "@/lib/api";
import { formatVideoTime } from "@/lib/youtube";
import { noteService } from "@/services/note-service";
import type { Note } from "@/types/note";

interface LessonGroup {
  key: string;
  notes: Note[];
}

interface CourseGroup {
  key: string;
  title: string;
  lessons: LessonGroup[];
}

const courseKey = (note: Note) => note.courseId ?? `excluido:${note.courseTitle}`;

/** Sem acento e sem diferença de maiúsculas. */
function normalize(text: string): string {
  return text
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .toLowerCase();
}

/** O servidor já entrega na ordem de curso e aula. */
function groupNotes(notes: Note[]): CourseGroup[] {
  const courses: CourseGroup[] = [];
  for (const note of notes) {
    let course = courses.at(-1);
    if (course?.key !== courseKey(note)) {
      course = { key: courseKey(note), title: note.courseTitle, lessons: [] };
      courses.push(course);
    }
    const lessonKey = note.lessonId ?? `excluida:${note.moduleTitle}/${note.lessonTitle}`;
    let lesson = course.lessons.at(-1);
    if (lesson?.key !== lessonKey) {
      lesson = { key: lessonKey, notes: [] };
      course.lessons.push(lesson);
    }
    lesson.notes.push(note);
  }
  return courses;
}

export default function NotesPage() {
  const [notes, setNotes] = useState<Note[] | null>(null);
  const [failed, setFailed] = useState(false);
  const [course, setCourse] = useState("");
  const [search, setSearch] = useState("");

  useEffect(() => {
    noteService
      .listAll()
      .then(setNotes)
      .catch((error) => {
        setFailed(true);
        toast.error(getErrorMessage(error));
      });
  }, []);

  const courses = useMemo(
    () => [...new Map((notes ?? []).map((note) => [courseKey(note), note.courseTitle])).entries()],
    [notes],
  );
  // Apagou a última anotação do curso filtrado: volta para todos
  const activeCourse = courses.some(([key]) => key === course) ? course : "";
  const filtered = useMemo(() => {
    const term = normalize(search.trim());
    return (notes ?? []).filter(
      (note) =>
        (!activeCourse || courseKey(note) === activeCourse) &&
        (!term || normalize(`${note.content}\n${note.lessonTitle}`).includes(term)),
    );
  }, [notes, activeCourse, search]);

  const exportTitle = courses.find(([key]) => key === activeCourse)?.[1] ?? "";

  return (
    <>
      <AppHeader title="Anotações" />
      <main className="mx-auto max-w-4xl space-y-6 px-4 py-8">
        <StudentAreaTabs />

        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <PageHeading className="text-xl font-semibold">Minhas anotações</PageHeading>
            <p className="text-sm text-muted-foreground">Só você vê suas anotações.</p>
          </div>
          {filtered.length > 0 && <ExportNotesButton title={exportTitle} notes={filtered} />}
        </div>

        {!notes && (
          <p className="text-muted-foreground">
            {failed ? "Não foi possível carregar suas anotações. Atualize a página." : "Carregando..."}
          </p>
        )}

        {notes?.length === 0 && (
          <Card>
            <CardContent className="space-y-3 py-10 text-center">
              <NotebookPen className="mx-auto size-10 text-muted-foreground" />
              <p className="text-muted-foreground">
                Você ainda não tem anotações. Escreva a primeira abaixo do vídeo de uma aula.
              </p>
            </CardContent>
          </Card>
        )}

        {notes && notes.length > 0 && (
          <>
            <div className="grid gap-3 sm:grid-cols-2">
              <Input
                type="search"
                aria-label="Buscar nas anotações"
                placeholder="Buscar no texto ou na aula"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
              />
              <NativeSelect
                aria-label="Filtrar por curso"
                value={activeCourse}
                onChange={(event) => setCourse(event.target.value)}
              >
                <option value="">Todos os cursos</option>
                {courses.map(([key, title]) => (
                  <option key={key} value={key}>
                    {title}
                  </option>
                ))}
              </NativeSelect>
            </div>

            {filtered.length === 0 && <p className="text-muted-foreground">Nenhuma anotação encontrada.</p>}

            {groupNotes(filtered).map((group) => (
              <section key={group.key} className="space-y-3">
                <h3 className="text-lg font-semibold wrap-anywhere">{group.title}</h3>
                {group.lessons.map((lesson) => (
                  <LessonCard
                    key={lesson.key}
                    notes={lesson.notes}
                    onUpdated={(updated) =>
                      setNotes((current) => current?.map((item) => (item.id === updated.id ? updated : item)) ?? null)
                    }
                    onDeleted={(id) => setNotes((current) => current?.filter((item) => item.id !== id) ?? null)}
                  />
                ))}
              </section>
            ))}
          </>
        )}
      </main>
    </>
  );
}

interface LessonCardProps {
  notes: Note[];
  onUpdated: (note: Note) => void;
  onDeleted: (id: string) => void;
}

function LessonCard({ notes, onUpdated, onDeleted }: LessonCardProps) {
  const [{ courseId, lessonId, lessonTitle, moduleTitle }] = notes;
  const path = courseId && lessonId ? `/cursos/${courseId}/aulas/${lessonId}` : null;

  return (
    <Card>
      <CardHeader className="space-y-1 wrap-anywhere">
        <p className="text-xs font-medium uppercase tracking-wide text-muted-foreground">{moduleTitle}</p>
        <CardTitle className="flex flex-wrap items-center gap-2 text-base">
          {path ? (
            <Link href={path} className="hover:underline">
              {lessonTitle}
            </Link>
          ) : (
            <>
              {lessonTitle} <Badge variant="outline">Aula excluída</Badge>
            </>
          )}
        </CardTitle>
      </CardHeader>
      <CardContent>
        <ul className="divide-y">
          {notes.map((note) => {
            const time = note.positionSeconds === null ? null : formatVideoTime(note.positionSeconds);
            return (
              <NoteItem
                key={note.id}
                note={note}
                moment={
                  time &&
                  (path ? (
                    <Link
                      href={`${path}?t=${note.positionSeconds}`}
                      aria-label={`Abrir a aula em ${time}`}
                      className="inline-flex min-h-10 items-center gap-1.5 font-medium text-primary hover:underline md:min-h-0"
                    >
                      <PlayCircle className="size-4" /> {time}
                    </Link>
                  ) : (
                    <span className="text-muted-foreground">{time}</span>
                  ))
                }
                onUpdated={onUpdated}
                onDeleted={onDeleted}
              />
            );
          })}
        </ul>
      </CardContent>
    </Card>
  );
}
