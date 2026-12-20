"use client";

import { Search, X } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

interface CatalogSearchBoxProps {
  value: string;
  onChange: (value: string) => void;
}

/** Campo de busca da área do aluno (S5-04). Filtra enquanto digita; Esc limpa. */
export function CatalogSearchBox({ value, onChange }: CatalogSearchBoxProps) {
  return (
    <form role="search" className="relative max-w-xl" onSubmit={(event) => event.preventDefault()}>
      <label htmlFor="catalog-search" className="sr-only">
        Buscar cursos e trilhas
      </label>
      <Search
        aria-hidden="true"
        className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
      />
      <Input
        id="catalog-search"
        type="search"
        value={value}
        onChange={(event) => onChange(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === "Escape" && value) {
            event.preventDefault();
            onChange("");
          }
        }}
        placeholder="Buscar cursos e trilhas"
        autoComplete="off"
        enterKeyHint="search"
        className="h-11 bg-card pr-11 pl-9 md:h-10 [&::-webkit-search-cancel-button]:hidden"
      />
      {value && (
        <Button
          type="button"
          variant="ghost"
          size="icon-sm"
          aria-label="Limpar busca"
          onClick={() => onChange("")}
          className="absolute top-1/2 right-1.5 -translate-y-1/2"
        >
          <X aria-hidden="true" />
        </Button>
      )}
    </form>
  );
}
