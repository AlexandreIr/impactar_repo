import Link from "next/link";
import { ClipboardCheck } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button, buttonVariants } from "@/components/ui/button";
import type { StudentCourse } from "@/types/learning";

/** Avaliação final na página do curso. Só aparece para matriculado em curso liberado com avaliação ativa. */
export function QuizSummaryCard({ course }: { course: StudentCourse }) {
  const { quiz } = course;
  if (!quiz || !course.enrolled || course.locked) return null;

  const ready = quiz.passed || course.progress.percent === 100;
  const label = quiz.passed ? "Refazer avaliação" : quiz.attempts > 0 ? "Tentar de novo" : "Fazer avaliação";

  return (
    <div className="space-y-3 rounded-lg border bg-card p-4">
      <div className="flex flex-wrap items-center gap-2">
        <ClipboardCheck className="size-5 text-primary" />
        <h2 className="font-semibold">Avaliação final</h2>
        {quiz.passed && <Badge>Aprovado</Badge>}
      </div>
      <p className="text-sm text-muted-foreground">
        {quiz.questionCount} {quiz.questionCount === 1 ? "questão" : "questões"} · nota mínima {quiz.passingScore}% ·
        tentativas ilimitadas
        {quiz.bestScore !== null && ` · sua melhor nota: ${quiz.bestScore}%`}
      </p>
      {ready ? (
        <Link
          href={`/cursos/${course.id}/avaliacao`}
          className={buttonVariants({ variant: quiz.passed ? "outline" : "default" })}
        >
          {label}
        </Link>
      ) : (
        <>
          <Button disabled>{label}</Button>
          <p className="text-sm text-muted-foreground">
            Conclua todas as aulas para liberar. O certificado sai depois da aprovação.
          </p>
        </>
      )}
    </div>
  );
}
