import { Fragment } from "react";
import Link from "next/link";
import { Lock } from "lucide-react";

import { cn } from "@/lib/utils";
import type { CourseRef } from "@/types/learning";

/** Cadeado + "Conclua Curso A para liberar", com link para cada curso que falta. */
export function MissingPrerequisites({ courses, className }: { courses: CourseRef[]; className?: string }) {
  return (
    <p className={cn("flex items-start gap-2 text-sm", className)}>
      <Lock className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
      <span className="min-w-0 wrap-anywhere">
        Conclua{" "}
        {courses.map((course, index) => (
          <Fragment key={course.id}>
            {index > 0 && (index === courses.length - 1 ? " e " : ", ")}
            <Link href={`/cursos/${course.id}`} className="font-medium text-primary underline underline-offset-3">
              {course.title}
            </Link>
          </Fragment>
        ))}{" "}
        para liberar.
      </span>
    </p>
  );
}
