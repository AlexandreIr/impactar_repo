"use client";

import { useEffect, useState, type ReactNode } from "react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { StudentAreaTabs } from "@/components/learning/student-area-tabs";
import { CourseCard } from "@/components/learning/course-card";
import { ProgressBar } from "@/components/learning/progress-bar";
import { ResumeActions, ResumeSummary } from "@/components/learning/resume-actions";
import { Thumbnail } from "@/components/learning/thumbnail";
import { TrailCard } from "@/components/learning/trail-card";
import { PageHeading } from "@/components/page-heading";
import { Card, CardContent } from "@/components/ui/card";
import { getErrorMessage } from "@/lib/api";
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

  useEffect(() => {
    learningService
      .home()
      .then(setHome)
      .catch((error) => toast.error(getErrorMessage(error)));
  }, []);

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

        {!home && <p className="text-muted-foreground">Carregando...</p>}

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
      </main>
    </>
  );
}
