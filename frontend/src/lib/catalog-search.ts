import type { CourseCard, LearningHome, TrailCard } from "@/types/learning";

/**
 * Busca no catálogo do aluno (S5-04, decisão D5): título e descrição de cursos e trilhas.
 *
 * Roda no navegador sobre o que o /learning/home já devolve (todos os cursos e trilhas
 * que o aluno pode ver). Se o catálogo crescer a ponto de pesar, trocar por um endpoint
 * /learning/search?q= que devolva o mesmo CatalogResults: a tela não muda.
 */

export const MIN_QUERY_LENGTH = 2;

export interface CatalogResults {
  trails: TrailCard[];
  courses: CourseCard[];
}

/** Minúsculas e sem acentos: "Educação" e "educacao" casam. */
export function normalize(text: string): string {
  return text.normalize("NFD").replace(/\p{Diacritic}/gu, "").toLowerCase();
}

/** Palavras da busca, já normalizadas. Busca curta demais não filtra (lista vazia). */
export function searchTerms(query: string): string[] {
  const trimmed = query.trim();
  if (trimmed.length < MIN_QUERY_LENGTH) return [];
  return normalize(trimmed).split(/\s+/).filter(Boolean);
}

/** Todas as palavras precisam aparecer no título ou na descrição (em qualquer ordem). */
function matches(item: { title: string; description: string | null }, terms: string[]): boolean {
  const haystack = normalize(`${item.title} ${item.description ?? ""}`);
  return terms.every((term) => haystack.includes(term));
}

/** Títulos que casam vêm antes dos que só casam pela descrição; empate mantém a ordem original. */
function byTitleFirst<T extends { title: string }>(items: T[], terms: string[]): T[] {
  const inTitle = (item: T) => terms.every((term) => normalize(item.title).includes(term));
  return [...items.filter(inTitle), ...items.filter((item) => !inTitle(item))];
}

/** Matriculados primeiro, depois os disponíveis; sem repetir o mesmo id. */
function unique<T extends { id: string }>(items: T[]): T[] {
  const seen = new Set<string>();
  return items.filter((item) => !seen.has(item.id) && seen.add(item.id));
}

export function searchCatalog(home: LearningHome, query: string): CatalogResults {
  const terms = searchTerms(query);
  if (!terms.length) return { trails: [], courses: [] };
  const trails = unique([...home.myTrails, ...home.availableTrails]).filter((trail) => matches(trail, terms));
  const courses = unique([...home.myCourses, ...home.availableCourses]).filter((course) => matches(course, terms));
  return { trails: byTitleFirst(trails, terms), courses: byTitleFirst(courses, terms) };
}
