"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useParams, useRouter, useSearchParams } from "next/navigation";
import { ArrowLeft, ArrowRight, CheckCircle2, ChevronDown, ExternalLink } from "lucide-react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { BackLink } from "@/components/back-link";
import { LessonOutline } from "@/components/learning/lesson-outline";
import { LinkifiedText } from "@/components/learning/linkified-text";
import { YouTubePlayer, type YouTubePlayerHandle } from "@/components/learning/youtube-player";
import { LessonNotes } from "@/components/notes/lesson-notes";
import { PageHeading } from "@/components/page-heading";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { getErrorMessage, getErrorStatus } from "@/lib/api";
import { cn } from "@/lib/utils";
import { learningService } from "@/services/learning-service";
import type { LessonPlayer, StudentCourse } from "@/types/learning";

export default function LessonPlayerPage() {
  const { courseId, lessonId } = useParams<{ courseId: string; lessonId: string }>();
  const router = useRouter();
  const playerRef = useRef<YouTubePlayerHandle>(null);

  // ?t=754: link de uma anotação para o momento do vídeo
  const momentParam = useSearchParams().get("t");
  const moment = momentParam && /^\d{1,5}$/.test(momentParam) ? Number(momentParam) : null;

  const [lesson, setLesson] = useState<LessonPlayer | null>(null);
  const [completed, setCompleted] = useState(false);
  const [course, setCourse] = useState<StudentCourse | null>(null);
  const [courseReloadKey, setCourseReloadKey] = useState(0);
  const [saving, setSaving] = useState(false);

  // Aula atual (ignora a anterior enquanto a nova carrega)
  useEffect(() => {
    let cancelled = false;
    learningService
      .lesson(lessonId)
      .then((data) => {
        if (cancelled) return;
        setLesson(data);
        setCompleted(data.completed);
        // registra o acesso: base do "continuar de onde parou"
        learningService.savePosition(data.id, data.lastPositionSeconds).catch(() => undefined);
      })
      .catch((error) => {
        if (cancelled) return;
        toast.error(getErrorMessage(error));
        router.replace(getErrorStatus(error) === 403 ? `/cursos/${courseId}` : "/cursos");
      });
    return () => {
      cancelled = true;
    };
  }, [lessonId, courseId, router]);

  // Sumário do curso (recarrega ao concluir aulas)
  useEffect(() => {
    learningService
      .course(courseId)
      .then(setCourse)
      .catch(() => undefined);
  }, [courseId, courseReloadKey]);

  const current = lesson?.id === lessonId ? lesson : null;

  const markCompleted = useCallback(
    async (value: boolean) => {
      if (!current) return;
      setSaving(true);
      try {
        const result = value
          ? await learningService.complete(current.id)
          : await learningService.uncomplete(current.id);
        setCompleted(result.completed);
        setCourseReloadKey((key) => key + 1);

        if (!value) return;
        if (result.certificateIssued) {
          toast.success("Parabéns! Seu certificado foi emitido.", {
            action: { label: "Ver certificados", onClick: () => router.push("/certificados") },
          });
        } else if (result.courseProgress.percent === 100 && result.quizPending) {
          toast.success("Aulas concluídas! Falta a avaliação final.", {
            action: { label: "Fazer avaliação", onClick: () => router.push(`/cursos/${current.courseId}/avaliacao`) },
          });
        } else if (result.courseProgress.percent === 100) {
          toast.success("Parabéns! Você concluiu o curso.");
        } else if (result.nextLessonId) {
          const nextPath = `/cursos/${current.courseId}/aulas/${result.nextLessonId}`;
          toast.success("Aula concluída!", {
            action: { label: "Próxima aula", onClick: () => router.push(nextPath) },
          });
        } else {
          toast.success("Aula concluída!");
        }
      } catch (error) {
        toast.error(getErrorMessage(error));
      } finally {
        setSaving(false);
      }
    },
    [current, router],
  );

  if (!current) {
    return (
      <>
        <AppHeader title="Cursos" />
        <main data-page="wide" className="mx-auto max-w-7xl px-4 py-8 text-muted-foreground">Carregando aula...</main>
      </>
    );
  }

  return (
    <>
      <AppHeader title="Cursos" />
      <main data-page="wide" className="mx-auto grid max-w-7xl grid-cols-[minmax(0,1fr)] gap-x-6 gap-y-5 px-4 py-4 md:grid-cols-[minmax(0,1fr)_260px] md:grid-rows-[auto_1fr] md:py-6 lg:grid-cols-[minmax(0,1fr)_340px]">
        <div className="min-w-0 space-y-5">
          <BackLink href={`/cursos/${current.courseId}`}>{current.courseTitle}</BackLink>

          {current.videoId ? (
            <YouTubePlayer
              key={current.id}
              videoId={current.videoId}
              title={current.title}
              ref={playerRef}
              startSeconds={moment ?? current.lastPositionSeconds}
              exactStart={moment !== null}
              onProgress={(seconds) => learningService.savePosition(current.id, seconds).catch(() => undefined)}
              // Aula concluída ao passar de 90% do vídeo (S6-05); quem pula direto para o fim também conta
              onNearlyComplete={() => {
                if (!completed) markCompleted(true);
              }}
            />
          ) : (
            <div className="flex aspect-video w-full items-center justify-center rounded-lg bg-muted text-sm text-muted-foreground">
              Esta aula não tem vídeo. Confira o conteúdo abaixo.
            </div>
          )}

          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="min-w-0 wrap-anywhere">
              <p className="text-xs font-medium uppercase tracking-wide text-muted-foreground">{current.moduleTitle}</p>
              <PageHeading className="text-xl font-semibold">{current.title}</PageHeading>
            </div>
            <Button
              className="max-sm:w-full"
              variant={completed ? "secondary" : "default"}
              onClick={() => markCompleted(!completed)}
              disabled={saving}
            >
              <CheckCircle2 className="size-4" />
              {completed ? "Concluída (desmarcar)" : "Marcar como concluída"}
            </Button>
          </div>

          <div className="flex justify-between gap-2">
            {current.previousLessonId ? (
              <Link
                href={`/cursos/${current.courseId}/aulas/${current.previousLessonId}`}
                className={buttonVariants({ variant: "outline", size: "sm" })}
              >
                <ArrowLeft className="size-4" /> Aula anterior
              </Link>
            ) : (
              <span />
            )}
            {current.nextLessonId && (
              <Link
                href={`/cursos/${current.courseId}/aulas/${current.nextLessonId}`}
                className={buttonVariants({ variant: "outline", size: "sm" })}
              >
                Próxima aula <ArrowRight className="size-4" />
              </Link>
            )}
          </div>

        </div>

        {/* Celular: abaixo da aula e recolhido. A partir de md: coluna ao lado do vídeo. */}
        <aside className="md:col-start-2 md:row-span-2 md:row-start-1">
          <CourseContentCard key={current.id} course={course} currentLessonId={current.id} />
        </aside>

        <div className="min-w-0 space-y-5">
          <LessonNotes
            key={current.id}
            lessonId={current.id}
            lessonTitle={current.title}
            getPosition={() => (current.videoId ? (playerRef.current?.getPosition() ?? 0) : null)}
            onSeek={(seconds) => playerRef.current?.seekTo(seconds)}
          />

          {current.description && (
            <Card>
              <CardHeader>
                <CardTitle className="text-base">Sobre esta aula</CardTitle>
              </CardHeader>
              <CardContent>
                <LinkifiedText text={current.description} />
              </CardContent>
            </Card>
          )}

          {current.materials.length > 0 && (
            <Card>
              <CardHeader>
                <CardTitle className="text-base">Materiais complementares</CardTitle>
              </CardHeader>
              <CardContent>
                <ul className="space-y-2">
                  {current.materials.map((material) => (
                    <li key={material.id}>
                      <a
                        href={material.url}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="inline-flex min-h-10 items-center gap-2 text-sm wrap-anywhere text-primary hover:underline md:min-h-0"
                      >
                        <ExternalLink className="size-4 shrink-0" /> {material.title}
                      </a>
                    </li>
                  ))}
                </ul>
              </CardContent>
            </Card>
          )}
        </div>
      </main>
    </>
  );
}

function CourseContentCard({ course, currentLessonId }: { course: StudentCourse | null; currentLessonId: string }) {
  const [open, setOpen] = useState(false); // só vale no celular; a partir de md a lista fica sempre visível

  return (
    <Card className="max-md:gap-0 max-md:py-0 md:sticky md:top-4">
      <button
        type="button"
        className="flex min-h-12 w-full items-center justify-between gap-3 rounded-xl px-4 text-left outline-none focus-visible:ring-3 focus-visible:ring-ring md:hidden"
        aria-expanded={open}
        aria-controls="course-content"
        onClick={() => setOpen((value) => !value)}
      >
        <span className="font-medium">Conteúdo do curso</span>
        <span className="flex items-center gap-2 text-sm text-muted-foreground">
          {course && `${course.progress.completedLessons} de ${course.progress.totalLessons} aulas`}
          <ChevronDown className={cn("size-4 transition-transform", open && "rotate-180")} />
        </span>
      </button>
      <CardHeader className="max-md:hidden">
        <CardTitle className="text-base">Conteúdo do curso</CardTitle>
      </CardHeader>
      <CardContent
        id="course-content"
        className={cn("max-md:border-t max-md:py-4 md:max-h-[70vh] md:overflow-y-auto", !open && "max-md:hidden")}
      >
        {course ? (
          <LessonOutline course={course} currentLessonId={currentLessonId} linkLessons />
        ) : (
          <p className="text-sm text-muted-foreground">Carregando...</p>
        )}
      </CardContent>
    </Card>
  );
}
