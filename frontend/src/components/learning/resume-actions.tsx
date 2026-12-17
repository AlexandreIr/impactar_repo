import Link from "next/link";
import { ArrowRight, PlayCircle } from "lucide-react";

import { buttonVariants } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { formatVideoTime } from "@/lib/youtube";
import type { ResumePoint } from "@/types/learning";

/** "Última aula: X · parou em 12:34". */
export function ResumeSummary({ resume, className }: { resume: ResumePoint; className?: string }) {
  return (
    <p className={cn("text-sm wrap-anywhere", className)}>
      Última aula: {resume.lessonTitle}
      {resume.positionSeconds > 0 && ` · parou em ${formatVideoTime(resume.positionSeconds)}`}
    </p>
  );
}

interface ResumeActionsProps {
  courseId: string;
  resume: ResumePoint;
  /** onDark: sobre a faixa azul da home. */
  tone?: "default" | "onDark";
}

/** Botão para a última aula vista e, se ela já foi concluída, outro para a próxima pendente. */
export function ResumeActions({ courseId, resume, tone = "default" }: ResumeActionsProps) {
  const label = !resume.started ? "Começar" : resume.lessonCompleted ? "Voltar à última aula" : "Continuar";

  return (
    <div className="flex flex-wrap gap-2">
      <Link
        href={`/cursos/${courseId}/aulas/${resume.lessonId}`}
        className={buttonVariants({ variant: tone === "onDark" ? "action" : "default", size: "lg" })}
      >
        <PlayCircle className="size-4" /> {label}
      </Link>
      {resume.nextLessonId && (
        <Link
          href={`/cursos/${courseId}/aulas/${resume.nextLessonId}`}
          title={resume.nextLessonTitle ?? undefined}
          className={cn(
            buttonVariants({ variant: "outline", size: "lg" }),
            tone === "onDark" &&
              "border-white/40 bg-transparent text-primary-foreground hover:bg-white/10 hover:text-primary-foreground",
          )}
        >
          Próxima aula <ArrowRight className="size-4" />
        </Link>
      )}
    </div>
  );
}
