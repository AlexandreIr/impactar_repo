"use client";

import { ArrowDown, ArrowUp, Plus, Trash2, X } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";

export interface OptionDraft {
  key: string;
  text: string;
}

export interface QuestionDraft {
  key: string;
  statement: string;
  options: OptionDraft[];
  /** key da alternativa certa. */
  correct: string | null;
}

const MIN_OPTIONS = 2;
const MAX_OPTIONS = 10;

export function newOption(text = ""): OptionDraft {
  return { key: crypto.randomUUID(), text };
}

export function newQuestion(): QuestionDraft {
  return { key: crypto.randomUUID(), statement: "", options: [1, 2, 3, 4].map(() => newOption()), correct: null };
}

interface QuestionEditorProps {
  question: QuestionDraft;
  index: number;
  total: number;
  error?: string;
  onChange: (question: QuestionDraft) => void;
  onMove: (direction: -1 | 1) => void;
  onDelete: () => void;
}

export function QuestionEditor({ question, index, total, error, onChange, onMove, onDelete }: QuestionEditorProps) {
  const number = index + 1;

  return (
    <Card id={`question-${question.key}`}>
      <CardHeader className="flex items-center justify-between gap-2">
        <CardTitle className="text-base">Questão {number}</CardTitle>
        <div className="flex gap-1">
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={`Subir questão ${number}`}
            disabled={index === 0}
            onClick={() => onMove(-1)}
          >
            <ArrowUp className="size-4" />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={`Descer questão ${number}`}
            disabled={index === total - 1}
            onClick={() => onMove(1)}
          >
            <ArrowDown className="size-4" />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={`Excluir questão ${number}`}
            onClick={onDelete}
          >
            <Trash2 className="size-4" />
          </Button>
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="space-y-2">
          <Label htmlFor={`statement-${question.key}`}>Enunciado</Label>
          <Textarea
            id={`statement-${question.key}`}
            value={question.statement}
            maxLength={5000}
            onChange={(event) => onChange({ ...question, statement: event.target.value })}
          />
        </div>

        <fieldset className="min-w-0 space-y-2">
          <legend className="mb-2 text-sm font-medium">Alternativas (marque a certa)</legend>
          {question.options.map((option, optionIndex) => (
            <div key={option.key} className="flex items-center gap-2">
              <label className="flex size-10 shrink-0 cursor-pointer items-center justify-center md:size-8">
                <input
                  type="radio"
                  name={`correct-${question.key}`}
                  aria-label={`Alternativa ${optionIndex + 1} é a certa`}
                  checked={question.correct === option.key}
                  onChange={() => onChange({ ...question, correct: option.key })}
                  className="size-4 accent-primary"
                />
              </label>
              <Input
                aria-label={`Alternativa ${optionIndex + 1}`}
                placeholder={`Alternativa ${optionIndex + 1}`}
                value={option.text}
                maxLength={1000}
                onChange={(event) =>
                  onChange({
                    ...question,
                    options: question.options.map((item) =>
                      item.key === option.key ? { ...item, text: event.target.value } : item,
                    ),
                  })
                }
              />
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label={`Remover alternativa ${optionIndex + 1}`}
                disabled={question.options.length <= MIN_OPTIONS}
                onClick={() =>
                  onChange({
                    ...question,
                    options: question.options.filter((item) => item.key !== option.key),
                    correct: question.correct === option.key ? null : question.correct,
                  })
                }
              >
                <X className="size-4" />
              </Button>
            </div>
          ))}
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={question.options.length >= MAX_OPTIONS}
            onClick={() => onChange({ ...question, options: [...question.options, newOption()] })}
          >
            <Plus className="size-4" /> Adicionar alternativa
          </Button>
        </fieldset>

        {error && (
          <p role="alert" className="text-sm text-destructive">
            {error}
          </p>
        )}
      </CardContent>
    </Card>
  );
}
