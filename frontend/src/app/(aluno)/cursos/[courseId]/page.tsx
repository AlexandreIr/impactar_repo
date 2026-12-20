"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { BackLink } from "@/components/back-link";
import { LessonOutline } from "@/components/learning/lesson-outline";
import { LinkifiedText } from "@/components/learning/linkified-text";
import { MissingPrerequisites } from "@/components/learning/missing-prerequisites";
import { ResumeActions, ResumeSummary } from "@/components/learning/resume-actions";
import { Thumbnail } from "@/components/learning/thumbnail";
import { PageHeading } from "@/components/page-heading";
import { QuizSummaryCard } from "@/components/quiz/quiz-summary-card";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { getErrorMessage } from "@/lib/api";
import { learningService } from "@/services/learning-service";
import type { StudentCourse } from "@/types/learning";

function lessonPath(course: StudentCourse) {
  return course.resume ? `/cursos/${course.id}/aulas/${course.resume.lessonId}` : null;
}

export default function StudentCoursePage() {
  const { courseId } = useParams<{ courseId: string }>();
  const router = useRouter();
  const [course, setCourse] = useState<StudentCourse | null>(null);
  const [enrolling, setEnrolling] = useState(false);

  useEffect(() => {
    learningService
      .course(courseId)
      .then(setCourse)
      .catch((error) => {
        toast.error(getErrorMessage(error));
        router.replace("/cursos");
      });
  }, [courseId, router]);

  async function handleEnroll() {
    setEnrolling(true);
    try {
      const enrolled = await learningService.enroll(courseId);
      toast.success("Matrícula realizada. Bons estudos!");
      const path = lessonPath(enrolled);
      if (path) router.push(path);
      else setCourse(enrolled);
    } catch (error) {
      toast.error(getErrorMessage(error));
    } finally {
      setEnrolling(false);
    }
  }

  if (!course) {
    return (
      <>
        <AppHeader title="Cursos" />
        <main className="mx-auto max-w-6xl px-4 py-8 text-muted-foreground">Carregando curso...</main>
      </>
    );
  }

  const path = lessonPath(course);

  return (
    <>
      <AppHeader title="Cursos" />
      <main className="mx-auto max-w-6xl space-y-6 px-4 py-8">
        <BackLink href="/cursos">Cursos</BackLink>

        <div className="grid gap-6 lg:grid-cols-[1fr_360px]">
          <div className="space-y-4">
            <Thumbnail src={course.thumbnailUrl} className="rounded-lg" />
            <div>
              <PageHeading className="text-2xl font-semibold">{course.title}</PageHeading>
              <p className="text-sm text-muted-foreground">
                {course.workloadHours ? `${course.workloadHours}h · ` : ""}
                {course.progress.totalLessons} aulas · {course.instructorName}
              </p>
            </div>

            {course.locked && (
              <div className="rounded-lg border bg-card p-4">
                <MissingPrerequisites courses={course.missingPrerequisites} />
              </div>
            )}

            {course.locked ? (
              <Button size="lg" disabled>
                {course.enrolled ? "Curso bloqueado" : "Matricular-se"}
              </Button>
            ) : course.enrolled ? (
              course.resume && (
                <div className="space-y-2">
                  <ResumeActions courseId={course.id} resume={course.resume} />
                  {course.resume.started && (
                    <ResumeSummary resume={course.resume} className="text-muted-foreground" />
                  )}
                </div>
              )
            ) : (
              <Button size="lg" onClick={handleEnroll} disabled={enrolling || !path}>
                {enrolling ? "Matriculando..." : path ? "Matricular-se" : "Curso sem aulas"}
              </Button>
            )}

            <QuizSummaryCard course={course} />

            {course.description && <LinkifiedText text={course.description} />}
          </div>

          <Card className="h-fit">
            <CardHeader>
              <CardTitle className="text-base">Conteúdo do curso</CardTitle>
            </CardHeader>
            <CardContent>
              <LessonOutline course={course} linkLessons={course.enrolled && !course.locked} />
            </CardContent>
          </Card>
        </div>
      </main>
    </>
  );
}
