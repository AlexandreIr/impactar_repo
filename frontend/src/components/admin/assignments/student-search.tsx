"use client";

import { useEffect, useState } from "react";

import { Input } from "@/components/ui/input";
import { userService } from "@/services/user-service";
import type { UserSummary } from "@/types/user";

const MIN_TERM = 2;
const DEBOUNCE_MS = 300;
const MAX_RESULTS = 50;

interface StudentSearchProps {
  id?: string;
  onSelect: (student: UserSummary) => void;
  disabled?: boolean;
}

/** Busca de alunos ativos por nome ou e-mail. */
export function StudentSearch({ id, onSelect, disabled }: StudentSearchProps) {
  const [term, setTerm] = useState("");
  const [results, setResults] = useState<UserSummary[]>([]);
  const [searching, setSearching] = useState(false);

  useEffect(() => {
    const trimmed = term.trim();
    if (trimmed.length < MIN_TERM) return;
    let cancelled = false;
    const timer = setTimeout(() => {
      userService
        .list({ search: trimmed, size: MAX_RESULTS })
        .then(
          (page) => !cancelled && setResults(page.content.filter((user) => user.active && user.role === "STUDENT")),
        )
        .catch(() => !cancelled && setResults([]))
        .finally(() => !cancelled && setSearching(false));
    }, DEBOUNCE_MS);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [term]);

  function handleTermChange(next: string) {
    setTerm(next);
    const searchable = next.trim().length >= MIN_TERM;
    setSearching(searchable);
    if (!searchable) setResults([]);
  }

  return (
    <div className="space-y-2">
      <Input
        id={id}
        autoComplete="off"
        className="h-10 md:h-8"
        placeholder="Buscar aluno por nome ou e-mail"
        value={term}
        onChange={(event) => handleTermChange(event.target.value)}
        disabled={disabled}
      />
      {term.trim().length >= MIN_TERM && (
        <div className="max-h-48 overflow-y-auto rounded-md border">
          {searching && <p className="px-3 py-2 text-sm text-muted-foreground">Buscando...</p>}
          {!searching && results.length === 0 && (
            <p className="px-3 py-2 text-sm text-muted-foreground">Nenhum aluno ativo encontrado.</p>
          )}
          {!searching &&
            results.map((user) => (
              <button
                key={user.id}
                type="button"
                onClick={() => {
                  onSelect(user);
                  handleTermChange("");
                }}
                className="block w-full px-3 py-2 text-left text-sm wrap-anywhere hover:bg-muted"
              >
                <span className="font-medium">{user.name}</span>
                <span className="block text-muted-foreground">{user.email}</span>
              </button>
            ))}
        </div>
      )}
    </div>
  );
}
