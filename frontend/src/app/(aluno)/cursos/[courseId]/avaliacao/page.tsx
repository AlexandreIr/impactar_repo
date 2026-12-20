"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { CheckCircle2, XCircle } from "lucide-react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { BackLink } from "@/components/back-link";
import { PageHeading } from "@/components/page-heading";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { getErrorMessage, getErrorStatus } from "@/lib/api";
import { cn } from "@/lib/utils";
import { quizService } from "@/services/quiz-service";
import type { QuizResult, StudentQuiz } from "@/types/quiz";

export default function StudentQuizPage() {
  const { courseId } = useParams<{ courseId: string }>();
  const router = useRouter();
  const topRef = useRef<HTMLDivElement>(null);

  const [quiz, setQuiz] = useState<StudentQuiz | null>(null);
  const [reloadKey, setReloadKey] = useState(0);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [result, setResult] = useState<QuizResult | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let cancelled = false;
    quizService
      .open(courseId)
      .then((data) => {
        if (!cancelled) setQuiz(data);
      })
      .catch((error) => {
        if (cancelled) return;
        toast.error(getErrorMessage(error));
        router.replace(`/cursos/${courseId}`);
      });
    return () => {
      cancelled = true;
    };
  }, [courseId, reloadKey, router]);

  if (!quiz) {
    return (
      <>
        <AppHeader title="Cursos" />
        <main className="mx-auto max-w-3xl px-4 py-8 text-muted-foreground">Carregando avaliação...</main>
      </>
    );
  }

  const total = quiz.questions.length;
  const answered = quiz.questions.filter((question) => answers[question.id]).length;
  const wrong = new Set(result?.wrongQuestionIds);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    try {
      setResult(await quizService.submit(courseId, answers));
      topRef.current?.scrollIntoView({ behavior: "smooth" });
    } catch (error) {
      toast.error(getErrorMessage(error));
      if (getErrorStatus(error) === 409) {
        setAnswers({});
        setReloadKey((key) => key + 1);
      }
    } finally {
      setSubmitting(false);
    }
  }

  function retry() {
    setResult(null);
    setAnswers({});
    topRef.current?.scrollIntoView({ behavior: "smooth" });
  }

  return (
    <>
      <AppHeader title="Cursos" />
      <main className="mx-auto max-w-3xl space-y-6 px-4 py-8">
        <div ref={topRef} className="space-y-3">
          <BackLink href={`/cursos/${courseId}`}>{quiz.courseTitle}</BackLink>
          <PageHeading className="text-2xl font-semibold">Avaliação final</PageHeading>
          <p className="text-sm text-muted-foreground">
            Nota mínima {quiz.passingScore}% · tentativas ilimitadas
            {!result && quiz.bestScore !== null && ` · sua melhor nota: ${quiz.bestScore}%`}
          </p>
        </div>

        {result && <ResultCard result={result} courseId={courseId} onRetry={retry} />}

        <form onSubmit={handleSubmit} className="space-y-4">
          {quiz.questions.map((question, index) => (
            <Card key={question.id}>
              <CardContent>
                <fieldset disabled={!!result || submitting} className="min-w-0 space-y-3">
                  <legend className="mb-3 whitespace-pre-line font-medium wrap-anywhere">
                    {index + 1}. {question.statement}
                  </legend>
                  {question.options.map((option) => {
                    const checked = answers[question.id] === option.id;
                    return (
                      <label
                        key={option.id}
                        className={cn(
                          "flex min-h-11 cursor-pointer items-center gap-3 rounded-lg border px-3 py-2 text-sm wrap-anywhere has-focus-visible:ring-3 has-focus-visible:ring-ring",
                          checked && "border-primary bg-secondary",
                          (result || submitting) && "cursor-default",
                        )}
                      >
                        <input
                          type="radio"
                          name={question.id}
                          value={option.id}
                          checked={checked}
                          required
                          onChange={() => setAnswers((current) => ({ ...current, [question.id]: option.id }))}
                          className="size-4 shrink-0 accent-primary"
                        />
                        <span className="min-w-0">{option.text}</span>
                      </label>
                    );
                  })}
                  {result && (
                    <p
                      className={cn(
                        "flex items-center gap-1.5 text-sm font-medium",
                        wrong.has(question.id) ? "text-destructive" : "text-primary",
                      )}
                    >
                      {wrong.has(question.id) ? <XCircle className="size-4" /> : <CheckCircle2 className="size-4" />}
                      {wrong.has(question.id) ? "Resposta errada" : "Resposta certa"}
                    </p>
                  )}
                </fieldset>
              </CardContent>
            </Card>
          ))}

          {!result && (
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-sm text-muted-foreground" role="status">
                {answered} de {total} respondidas
              </p>
              <Button type="submit" size="lg" className="max-sm:w-full" disabled={submitting}>
                {submitting ? "Enviando..." : "Enviar respostas"}
              </Button>
            </div>
          )}
        </form>
      </main>
    </>
  );
}

function ResultCard({ result, courseId, onRetry }: { result: QuizResult; courseId: string; onRetry: () => void }) {
  return (
    <Card role="status">
      <CardContent className="space-y-3">
        <p className="text-lg font-semibold">
          {result.passed ? "Você foi aprovado!" : "Ainda não foi desta vez."} Sua nota: {result.score}%
        </p>
        <p className="text-sm text-muted-foreground">
          Você acertou {result.correctAnswers} de {result.totalQuestions}. A nota mínima é {result.passingScore}%.
          {result.certificateIssued && " Seu certificado foi emitido."}
        </p>
        <div className="flex flex-wrap gap-2">
          {result.certificateIssued && (
            <Link href="/certificados" className={buttonVariants()}>
              Ver certificados
            </Link>
          )}
          <Button variant={result.passed ? "outline" : "default"} onClick={onRetry}>
            {result.passed ? "Refazer" : "Tentar de novo"}
          </Button>
          <Link href={`/cursos/${courseId}`} className={buttonVariants({ variant: "outline" })}>
            Voltar ao curso
          </Link>
        </div>
      </CardContent>
    </Card>
  );
}
