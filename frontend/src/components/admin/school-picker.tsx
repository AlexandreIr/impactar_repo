"use client";

import { useEffect, useState } from "react";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { userService } from "@/services/user-service";
import type { SchoolOption } from "@/types/user";

const MIN_TERM = 2;
const DEBOUNCE_MS = 300;

interface SchoolPickerProps {
  id?: string;
  value: SchoolOption | null;
  onChange: (school: SchoolOption | null) => void;
  disabled?: boolean;
  /** Padrão: todas as escolas (admin). A referência precisa ser estável entre renderizações. */
  search?: (term: string) => Promise<SchoolOption[]>;
  placeholder?: string;
  /** Erro do campo (S5-03): marca o campo e liga a mensagem ao leitor de tela */
  "aria-invalid"?: boolean;
  "aria-describedby"?: string;
}

const searchAllSchools = (term: string) => userService.searchSchools(term);

/** Busca de escola por nome da escola ou da diretoria. */
export function SchoolPicker({
  id,
  value,
  onChange,
  disabled,
  search = searchAllSchools,
  placeholder = "Buscar escola ou diretoria",
  "aria-invalid": ariaInvalid,
  "aria-describedby": ariaDescribedBy,
}: SchoolPickerProps) {
  const [term, setTerm] = useState("");
  const [results, setResults] = useState<SchoolOption[]>([]);
  const [searching, setSearching] = useState(false);

  useEffect(() => {
    const trimmed = term.trim();
    if (trimmed.length < MIN_TERM) return;
    let cancelled = false;
    const timer = setTimeout(() => {
      search(trimmed)
        .then((found) => !cancelled && setResults(found))
        .catch(() => !cancelled && setResults([]))
        .finally(() => !cancelled && setSearching(false));
    }, DEBOUNCE_MS);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [term, search]);

  function handleTermChange(next: string) {
    setTerm(next);
    const searchable = next.trim().length >= MIN_TERM;
    setSearching(searchable);
    if (!searchable) setResults([]);
  }

  function select(school: SchoolOption) {
    onChange(school);
    setTerm("");
    setResults([]);
  }

  if (value) {
    return (
      <div className="flex items-start justify-between gap-3 rounded-md border px-3 py-2 text-sm">
        <div>
          <p className="font-medium">{value.name}</p>
          <p className="text-muted-foreground">{value.directorateName}</p>
        </div>
        <Button type="button" size="sm" variant="ghost" onClick={() => onChange(null)} disabled={disabled}>
          Remover
        </Button>
      </div>
    );
  }

  const trimmed = term.trim();

  return (
    <div className="space-y-2">
      <Input
        id={id}
        autoComplete="off"
        placeholder={placeholder}
        value={term}
        onChange={(event) => handleTermChange(event.target.value)}
        disabled={disabled}
        aria-invalid={ariaInvalid}
        aria-describedby={ariaDescribedBy}
      />
      {trimmed.length >= MIN_TERM && (
        <div className="max-h-48 overflow-y-auto rounded-md border">
          {searching && <p className="px-3 py-2 text-sm text-muted-foreground">Buscando...</p>}
          {!searching && results.length === 0 && (
            <p className="px-3 py-2 text-sm text-muted-foreground">Nenhuma escola encontrada.</p>
          )}
          {!searching &&
            results.map((school) => (
              <button
                key={school.id}
                type="button"
                onClick={() => select(school)}
                className="block w-full px-3 py-2 text-left text-sm hover:bg-muted"
              >
                <span className="font-medium">{school.name}</span>
                <span className="block text-muted-foreground">{school.directorateName}</span>
              </button>
            ))}
        </div>
      )}
    </div>
  );
}
