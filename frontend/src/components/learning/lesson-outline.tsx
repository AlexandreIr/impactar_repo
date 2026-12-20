import Link from "next/link";
import { CheckCircle2, Circle, ClipboardCheck, PlayCircle } from "lucide-react";

import { ProgressBar } from "@/components/learning/progress-bar";
import { cn } from "@/lib/utils";
import type { StudentCourse } from "@/types/learning";

interface LessonOutlineProps {
  course: StudentCourse;
  currentLessonId?: string;
  /** Sem matrícula ou com pré-requisito pendente, as aulas aparecem sem link. */
  linkLessons: boolean;
}

export function LessonOutline({ course, currentLessonId, linkLessons }: LessonOutlineProps) {
  return (
    <div className="space-y-4">
      {course.enrolled && (
        <div className="space-y-1.5">
          <ProgressBar percent={course.progress.percent} label="Progresso no curso" />
          <p className="text-xs text-muted-foreground">
            {course.progress.percent}% · {course.progress.completedLessons} de {course.progress.totalLessons} aulas
            concluídas
          </p>
        </div>
      )}

      {course.modules.map((courseModule, moduleIndex) => (
        <div key={courseModule.id} className="space-y-1">
          <p className="text-xs font-semibold uppercase tracking-wide wrap-anywhere text-muted-foreground">
            Módulo {moduleIndex + 1} · {courseModule.title}
          </p>
          <ul className="space-y-0.5">
            {courseModule.lessons.map((lesson) => {
              const current = lesson.id === currentLessonId;
              const Icon = lesson.completed ? CheckCircle2 : current ? PlayCircle : Circle;
              const content = (
                <>
                  <Icon
                    className={cn(
                      "size-4 shrink-0",
                      lesson.completed ? "text-primary" : "text-muted-foreground",
                    )}
                  />
                  <span className="line-clamp-2 wrap-anywhere">{lesson.title}</span>
                </>
              );
              const className = cn(
                "flex min-h-10 items-center gap-2 rounded-md px-2 py-1.5 text-sm md:min-h-0 md:items-start",
                current && "bg-muted font-medium",
                linkLessons && !current && "hover:bg-muted/60",
              );

              return (
                <li key={lesson.id}>
                  {linkLessons ? (
                    <Link
                      href={`/cursos/${course.id}/aulas/${lesson.id}`}
                      className={className}
                      aria-current={current ? "page" : undefined}
                    >
                      {content}
                    </Link>
                  ) : (
                    <div className={className}>{content}</div>
                  )}
                </li>
              );
            })}
          </ul>
        </div>
      ))}

      {course.quiz && <QuizRow course={course} linked={linkLessons} />}
    </div>
  );
}

/** Avaliação final: vira link quando todas as aulas foram concluídas. */
function QuizRow({ course, linked }: { course: StudentCourse; linked: boolean }) {
  const passed = course.quiz?.passed ?? false;
  const ready = linked && (passed || course.progress.percent === 100);
  const Icon = passed ? CheckCircle2 : ClipboardCheck;
  const className = "flex min-h-10 items-center gap-2 rounded-md px-2 py-1.5 text-sm md:min-h-0";
  const content = (
    <>
      <Icon className={cn("size-4 shrink-0", passed ? "text-primary" : "text-muted-foreground")} />
      Avaliação final
    </>
  );

  return (
    <div className="border-t pt-3">
      {ready ? (
        <Link href={`/cursos/${course.id}/avaliacao`} className={cn(className, "hover:bg-muted/60")}>
          {content}
        </Link>
      ) : (
        <div className={cn(className, "text-muted-foreground")}>{content}</div>
      )}
    </div>
  );
}
