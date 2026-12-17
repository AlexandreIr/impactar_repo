"use client";

import { useState } from "react";
import { X } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import type { CoursePrerequisite, PrerequisiteOption } from "@/types/course";

const MAX_RESULTS = 20;

/** Busca sem diferenciar maiúsculas nem acentos. */
function normalize(value: string): string {
  return value
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .toLowerCase();
}

interface PrerequisitePickerProps {
  id?: string;
  /** Cursos publicados, sem o próprio curso. */
  options: PrerequisiteOption[];
  value: CoursePrerequisite[];
  onChange: (value: CoursePrerequisite[]) => void;
}

export function PrerequisitePicker({ id, options, value, onChange }: PrerequisitePickerProps) {
  const [term, setTerm] = useState("");
  const query = normalize(term.trim());
  const results = query
    ? options
        .filter((option) => !value.some((item) => item.id === option.id) && normalize(option.title).includes(query))
        .slice(0, MAX_RESULTS)
    : [];

  return (
    <div className="space-y-2">
      {value.length > 0 && (
        <ul className="space-y-2">
          {value.map((item) => (
            <li
              key={item.id}
              className="flex items-center justify-between gap-2 rounded-md bg-secondary pl-3 text-sm text-secondary-foreground"
            >
              <span className="min-w-0 py-1.5 wrap-anywhere">
                {item.title}
                {!item.published && " (despublicado: não é cobrado)"}
              </span>
              <Button
                type="button"
                size="icon"
                variant="ghost"
                className="size-10 sm:size-8"
                aria-label={`Remover pré-requisito ${item.title}`}
                onClick={() => onChange(value.filter((other) => other.id !== item.id))}
              >
                <X />
              </Button>
            </li>
          ))}
        </ul>
      )}
      <Input
        id={id}
        autoComplete="off"
        placeholder="Buscar curso publicado"
        value={term}
        onChange={(event) => setTerm(event.target.value)}
        onKeyDown={(event) => {
          // Enter na busca não envia o formulário do curso
          if (event.key === "Enter") event.preventDefault();
        }}
      />
      {query && (
        <div className="max-h-48 overflow-y-auto rounded-md border">
          {results.length === 0 && <p className="px-3 py-2 text-sm text-muted-foreground">Nenhum curso encontrado.</p>}
          {results.map((option) => (
            <button
              key={option.id}
              type="button"
              className="block min-h-10 w-full px-3 py-2 text-left text-sm wrap-anywhere hover:bg-muted"
              onClick={() => {
                onChange([...value, { ...option, published: true }]);
                setTerm("");
              }}
            >
              {option.title}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
