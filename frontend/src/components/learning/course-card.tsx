import Link from "next/link";

import { MissingPrerequisites } from "@/components/learning/missing-prerequisites";
import { ProgressBar } from "@/components/learning/progress-bar";
import { Thumbnail } from "@/components/learning/thumbnail";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent } from "@/components/ui/card";
import type { CourseCard as CourseCardData } from "@/types/learning";

export function CourseCard({ course, position }: { course: CourseCardData; position?: number }) {
  return (
    // O link do título cobre o card inteiro (after:inset-0); os links dos pré-requisitos ficam acima dele
    <div className="group relative h-full">
      <Card className="h-full overflow-hidden pt-0 transition-shadow group-hover:shadow-md">
        <Thumbnail src={course.thumbnailUrl} />
        <CardContent className="space-y-2 wrap-anywhere">
          <div className="flex items-start justify-between gap-2">
            <h3 className="font-semibold leading-snug">
              {position !== undefined && <span className="mr-1.5 text-muted-foreground">{position}.</span>}
              <Link
                href={`/cursos/${course.id}`}
                className="outline-none after:absolute after:inset-0 after:rounded-xl focus-visible:after:ring-3 focus-visible:after:ring-ring"
              >
                {course.title}
              </Link>
            </h3>
            {course.completed && <Badge>Concluído</Badge>}
            {course.locked && <Badge variant="outline">Bloqueado</Badge>}
          </div>
          <p className="text-sm text-muted-foreground">
            {course.workloadHours ? `${course.workloadHours}h · ` : ""}
            {course.instructorName}
          </p>
          {course.description && (
            <p className="line-clamp-2 text-sm text-muted-foreground">{course.description}</p>
          )}
          {course.locked && (
            <MissingPrerequisites courses={course.missingPrerequisites} className="[&_a]:relative [&_a]:z-10" />
          )}
          {course.enrolled ? (
            <div className="space-y-1 pt-1">
              <ProgressBar percent={course.progress.percent} label="Progresso no curso" />
              <p className="text-xs text-muted-foreground">
                {course.progress.percent}% · {course.progress.completedLessons} de {course.progress.totalLessons} aulas
              </p>
            </div>
          ) : (
            <p className="pt-1 text-xs text-muted-foreground">{course.progress.totalLessons} aulas</p>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
