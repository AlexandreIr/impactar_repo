"use client";

import { useEffect, useMemo, useState, type ReactNode } from "react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { CatalogSearchBox } from "@/components/learning/catalog-search-box";
import { StudentAreaTabs } from "@/components/learning/student-area-tabs";
import { CourseCard } from "@/components/learning/course-card";
import { ProgressBar } from "@/components/learning/progress-bar";
import { ResumeActions, ResumeSummary } from "@/components/learning/resume-actions";
import { Thumbnail } from "@/components/learning/thumbnail";
import { TrailCard } from "@/components/learning/trail-card";
import { PageHeading } from "@/components/page-heading";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { getErrorMessage } from "@/lib/api";
import { searchCatalog, searchTerms } from "@/lib/catalog-search";
import { learningService } from "@/services/learning-service";
import type { LearningHome, TrailCard as TrailCardData } from "@/types/learning";
import type { AssignmentStatus } from "@/types/trail";

const STATUS_ORDER: Record<AssignmentStatus, number> = { ATRASADA: 0, EM_DIA: 1, CONCLUIDA: 2 };

/** Atrasadas primeiro, depois pelo prazo mais próximo (sem prazo no fim); concluídas por último. */
function byUrgency(a: TrailCardData, b: TrailCardData): number {
  if (!a.assignment || !b.assignment) return 0;
  return (
    STATUS_ORDER[a.assignment.status] - STATUS_ORDER[b.assignment.status] ||
    (a.assignment.dueDate ?? "9999").localeCompare(b.assignment.dueDate ?? "9999")
  );
}

/** Mantém a busca no endereço (?q=): voltar de um curso traz a busca de volta. */
function readQueryFromUrl(): string {
  return new URLSearchParams(window.location.search).get("q") ?? "";
}

function writeQueryToUrl(query: string) {
  const url = new URL(window.location.href);
  if (query.trim()) url.searchParams.set("q", query);
  else url.searchParams.delete("q");
  window.history.replaceState(window.history.state, "", url);
}

function resultsMessage(trails: number, courses: number, query: string): string {
  const total = trails + courses;
  if (!total) return `Nenhum curso ou trilha encontrado para “${query.trim()}”.`;
  const parts = [
    trails && `${trails} ${trails === 1 ? "trilha" : "trilhas"}`,
    courses && `${courses} ${courses === 1 ? "curso" : "cursos"}`,
  ].filter(Boolean);
  return `${parts.join(" e ")} para “${query.trim()}”.`;
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-3">
      <h2 className="text-lg font-semibold">{title}</h2>
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{children}</div>
    </section>
  );
}

export default function StudentHomePage() {
  const [home, setHome] = useState<LearningHome | null>(null);
  const [query, setQuery] = useState("");

  useEffect(() => {
    learningService
      .home()
      .then(setHome)
      .catch((error) => toast.error(getErrorMessage(error)));
  }, []);

  // A busca vem do endereço só depois de montar (evita useSearchParams + Suspense)
  useEffect(() => {
    const fromUrl = readQueryFromUrl();
    // eslint-disable-next-line react-hooks/set-state-in-effect -- leitura única do ?q= ao montar
    if (fromUrl) setQuery(fromUrl);
  }, []);

  const changeQuery = (value: string) => {
    setQuery(value);
    writeQueryToUrl(value);
  };

  const searching = searchTerms(query).length > 0;
  const results = useMemo(() => (home && searching ? searchCatalog(home, query) : null), [home, query, searching]);

  const recent = home?.continueLearning;
  const mandatoryTrails = (home?.myTrails ?? []).filter((trail) => trail.assignment).sort(byUrgency);
  const otherTrails = (home?.myTrails ?? []).filter((trail) => !trail.assignment);
  const isEmpty =
    home &&
    !home.myTrails.length &&
    !home.myCourses.length &&
    !home.availableTrails.length &&
    !home.availableCourses.length;

  return (
    <>
      <AppHeader title="Cursos" />
      <main className="mx-auto max-w-6xl space-y-10 px-4 py-8">
        <PageHeading className="sr-only">Cursos</PageHeading>
        <StudentAreaTabs />

        <div className="space-y-2">
          <CatalogSearchBox value={query} onChange={changeQuery} />
          {/* Sempre no DOM: o leitor de tela anuncia o total a cada mudança da busca */}
          <p role="status" className="text-sm text-muted-foreground">
            {results ? resultsMessage(results.trails.length, results.courses.length, query) : ""}
          </p>
        </div>

        {!home && <p className="text-muted-foreground">Carregando...</p>}

        {results && (
          <>
            {results.trails.length > 0 && (
              <Section title="Trilhas">
                {results.trails.map((trail) => (
                  <TrailCard key={trail.id} trail={trail} />
                ))}
              </Section>
            )}
            {results.courses.length > 0 && (
              <Section title="Cursos">
                {results.courses.map((course) => (
                  <CourseCard key={course.id} course={course} />
                ))}
              </Section>
            )}
            {!results.trails.length && !results.courses.length && (
              <Card>
                <CardContent className="flex flex-col items-center gap-3 py-10 text-center text-muted-foreground">
                  <p>Confira a grafia ou tente outras palavras.</p>
                  <Button variant="outline" onClick={() => changeQuery("")}>
                    Limpar busca
                  </Button>
                </CardContent>
              </Card>
            )}
          </>
        )}

        {!results && (
          <>
            {mandatoryTrails.length > 0 && (
              <Section title="Obrigatórias">
                {mandatoryTrails.map((trail) => (
                  <TrailCard key={trail.id} trail={trail} />
                ))}
              </Section>
            )}

            {recent && (
              <Card className="overflow-hidden border-0 bg-primary py-0 text-primary-foreground ring-0">
                <CardContent className="flex flex-col gap-4 p-0 sm:flex-row">
                  <Thumbnail src={recent.thumbnailUrl} className="sm:w-72" />
                  <div className="flex min-w-0 flex-1 flex-col justify-center gap-3 p-5 sm:pl-0">
                    <p className="text-xs font-semibold uppercase tracking-wide text-progress">Continue de onde parou</p>
                    <div>
                      <h2 className="text-xl font-semibold wrap-anywhere">{recent.courseTitle}</h2>
                      <ResumeSummary resume={recent.resume} className="text-primary-foreground/80" />
                    </div>
                    <div className="max-w-sm space-y-1">
                      <ProgressBar percent={recent.progress.percent} label="Progresso no curso" className="bg-white/20" />
                      <p className="text-xs text-primary-foreground/80">{recent.progress.percent}% concluído</p>
                    </div>
                    <ResumeActions courseId={recent.courseId} resume={recent.resume} tone="onDark" />
                  </div>
                </CardContent>
              </Card>
            )}

            {isEmpty && (
              <Card>
                <CardContent className="py-10 text-center text-muted-foreground">
                  Nenhum curso disponível ainda. Volte em breve!
                </CardContent>
              </Card>
            )}

            {otherTrails.length > 0 && (
              <Section title="Minhas trilhas">
                {otherTrails.map((trail) => (
                  <TrailCard key={trail.id} trail={trail} />
                ))}
              </Section>
            )}

            {!!home?.myCourses.length && (
              <Section title="Meus cursos">
                {home.myCourses.map((course) => (
                  <CourseCard key={course.id} course={course} />
                ))}
              </Section>
            )}

            {!!home?.availableTrails.length && (
              <Section title="Trilhas disponíveis">
                {home.availableTrails.map((trail) => (
                  <TrailCard key={trail.id} trail={trail} />
                ))}
              </Section>
            )}

            {!!home?.availableCourses.length && (
              <Section title="Cursos disponíveis">
                {home.availableCourses.map((course) => (
                  <CourseCard key={course.id} course={course} />
                ))}
              </Section>
            )}
          </>
        )}
      </main>
    </>
  );
}
