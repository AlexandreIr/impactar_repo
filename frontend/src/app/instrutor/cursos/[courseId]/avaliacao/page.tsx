"use client";

import { useEffect, useState, type FormEvent } from "react";
import { useParams, useRouter } from "next/navigation";
import { Plus } from "lucide-react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { BackLink } from "@/components/back-link";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { PageHeading } from "@/components/page-heading";
import { newOption, newQuestion, QuestionEditor, type QuestionDraft } from "@/components/quiz/question-editor";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { getErrorMessage } from "@/lib/api";
import { quizService } from "@/services/quiz-service";
import type { QuizEditor } from "@/types/quiz";

interface QuizDraft {
  active: boolean;
  /** Texto do campo: pode ficar vazio enquanto a pessoa digita. */
  passingScore: string;
  questions: QuestionDraft[];
}

function toDraft(quiz: QuizEditor): QuizDraft {
  return {
    active: quiz.active,
    passingScore: String(quiz.passingScore),
    questions: quiz.questions.map((question) => {
      const options = question.options.map((option) => newOption(option.text));
      const correct = options[question.options.findIndex((option) => option.correct)]?.key ?? null;
      return { key: question.id, statement: question.statement, options, correct };
    }),
  };
}

function questionError(question: QuestionDraft): string | undefined {
  if (!question.statement.trim()) return "Escreva o enunciado.";
  if (question.options.some((option) => !option.text.trim()))
    return "Preencha todas as alternativas ou remova as vazias.";
  if (!question.correct) return "Marque a alternativa certa.";
  return undefined;
}

export default function QuizEditorPage() {
  const { courseId } = useParams<{ courseId: string }>();
  const router = useRouter();

  const [draft, setDraft] = useState<QuizDraft | null>(null);
  const [dirty, setDirty] = useState(false);
  const [saving, setSaving] = useState(false);
  const [showErrors, setShowErrors] = useState(false);
  const [deleting, setDeleting] = useState<string | null>(null);
  const [leaving, setLeaving] = useState(false);

  useEffect(() => {
    let cancelled = false;
    quizService
      .edit(courseId)
      .then((quiz) => {
        if (!cancelled) setDraft(toDraft(quiz));
      })
      .catch((error) => {
        if (cancelled) return;
        toast.error(getErrorMessage(error));
        router.replace("/instrutor");
      });
    return () => {
      cancelled = true;
    };
  }, [courseId, router]);

  useEffect(() => {
    if (!dirty) return;
    const onBeforeUnload = (event: BeforeUnloadEvent) => event.preventDefault();
    window.addEventListener("beforeunload", onBeforeUnload);
    return () => window.removeEventListener("beforeunload", onBeforeUnload);
  }, [dirty]);

  if (!draft) {
    return (
      <>
        <AppHeader title="Área do Instrutor" />
        <main className="mx-auto max-w-3xl px-4 py-8 text-muted-foreground">Carregando avaliação...</main>
      </>
    );
  }

  const score = Number(draft.passingScore);
  const scoreValid = Number.isInteger(score) && score >= 1 && score <= 100;

  function update(changes: Partial<QuizDraft>) {
    setDraft((current) => current && { ...current, ...changes });
    setDirty(true);
  }

  function moveQuestion(index: number, direction: -1 | 1) {
    if (!draft) return;
    const questions = [...draft.questions];
    [questions[index], questions[index + direction]] = [questions[index + direction], questions[index]];
    update({ questions });
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!draft) return;
    setShowErrors(true);

    const invalid = draft.questions.find(questionError);
    if (!scoreValid || invalid) {
      toast.error("Revise os campos destacados.");
      document
        .getElementById(scoreValid && invalid ? `question-${invalid.key}` : "passing-score")
        ?.scrollIntoView({ behavior: "smooth", block: "center" });
      return;
    }
    if (draft.active && draft.questions.length === 0) {
      toast.error("Adicione pelo menos uma questão antes de ativar a avaliação.");
      return;
    }

    setSaving(true);
    try {
      const saved = await quizService.save(courseId, {
        active: draft.active,
        passingScore: score,
        questions: draft.questions.map((question) => ({
          statement: question.statement,
          options: question.options.map((option) => ({
            text: option.text,
            correct: option.key === question.correct,
          })),
        })),
      });
      setDraft(toDraft(saved));
      setDirty(false);
      setShowErrors(false);
      toast.success(saved.active ? "Avaliação salva e ativa." : "Avaliação salva. Ela ainda não está ativa.");
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <AppHeader title="Área do Instrutor" />
      <main className="mx-auto max-w-3xl space-y-6 px-4 py-8">
        <div
          onClickCapture={(event) => {
            if (!dirty) return;
            event.preventDefault();
            event.stopPropagation();
            setLeaving(true);
          }}
        >
          <BackLink href={`/instrutor/cursos/${courseId}`}>Voltar ao curso</BackLink>
        </div>
        <PageHeading className="text-xl font-semibold">Avaliação final</PageHeading>

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <fieldset disabled={saving} className="min-w-0 space-y-4">
            <Card>
              <CardContent className="space-y-4">
                <label className="flex min-h-10 cursor-pointer items-start gap-3">
                  <input
                    type="checkbox"
                    checked={draft.active}
                    onChange={(event) => update({ active: event.target.checked })}
                    className="mt-0.5 size-5 shrink-0 accent-primary"
                  />
                  <span>
                    <span className="block font-medium">Exigir aprovação para concluir o curso</span>
                    <span className="block text-sm text-muted-foreground">
                      O certificado só sai depois que o aluno concluir as aulas e atingir a nota mínima. Quem já tem o
                      certificado não é afetado.
                    </span>
                  </span>
                </label>
                <div className="space-y-2">
                  <Label htmlFor="passing-score">Nota mínima (%)</Label>
                  <Input
                    id="passing-score"
                    type="number"
                    inputMode="numeric"
                    min={1}
                    max={100}
                    className="w-28"
                    value={draft.passingScore}
                    aria-invalid={!scoreValid}
                    onChange={(event) => update({ passingScore: event.target.value })}
                  />
                  {!scoreValid && <p className="text-sm text-destructive">Informe um número inteiro de 1 a 100.</p>}
                </div>
              </CardContent>
            </Card>

            {draft.questions.map((question, index) => (
              <QuestionEditor
                key={question.key}
                question={question}
                index={index}
                total={draft.questions.length}
                error={showErrors ? questionError(question) : undefined}
                onChange={(changed) =>
                  update({ questions: draft.questions.map((item) => (item.key === changed.key ? changed : item)) })
                }
                onMove={(direction) => moveQuestion(index, direction)}
                onDelete={() => setDeleting(question.key)}
              />
            ))}

            <div className="flex flex-wrap justify-between gap-3">
              <Button
                type="button"
                variant="outline"
                onClick={() => update({ questions: [...draft.questions, newQuestion()] })}
              >
                <Plus className="size-4" /> Adicionar questão
              </Button>
              <Button type="submit" disabled={!dirty}>
                {saving ? "Salvando..." : "Salvar avaliação"}
              </Button>
            </div>
          </fieldset>
        </form>
      </main>

      {deleting && (
        <ConfirmDialog
          title="Excluir questão"
          description="A questão sai da avaliação quando você salvar."
          confirmLabel="Excluir"
          destructive
          onConfirm={async () => update({ questions: draft.questions.filter((item) => item.key !== deleting) })}
          onOpenChange={(open) => !open && setDeleting(null)}
        />
      )}

      {leaving && (
        <ConfirmDialog
          title="Sair sem salvar"
          description="As alterações na avaliação serão perdidas."
          confirmLabel="Sair sem salvar"
          destructive
          onConfirm={async () => router.push(`/instrutor/cursos/${courseId}`)}
          onOpenChange={setLeaving}
        />
      )}
    </>
  );
}
