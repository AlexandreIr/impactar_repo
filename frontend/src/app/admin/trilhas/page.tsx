"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ChevronRight, Plus } from "lucide-react";
import { toast } from "sonner";

import { TrailFormDialog } from "@/components/admin/trail-form-dialog";
import { AppHeader } from "@/components/app-header";
import { PageHeading } from "@/components/page-heading";
import { Badge } from "@/components/ui/badge";
import { Button, buttonVariants } from "@/components/ui/button";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { getErrorMessage } from "@/lib/api";
import { trailAdminService } from "@/services/trail-admin-service";
import type { TrailAdminSummary } from "@/types/trail";

export default function AdminTrailsPage() {
  const router = useRouter();
  const [trails, setTrails] = useState<TrailAdminSummary[] | null>(null);
  const [creating, setCreating] = useState(false);

  useEffect(() => {
    trailAdminService
      .list()
      .then(setTrails)
      .catch((error) => {
        toast.error(getErrorMessage(error));
        setTrails([]);
      });
  }, []);

  return (
    <>
      <AppHeader title="Administração" />
      <main className="mx-auto max-w-6xl space-y-6 px-4 py-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <PageHeading className="text-xl font-semibold">Trilhas</PageHeading>
            <p className="text-sm text-muted-foreground">
              {trails ? `${trails.length} trilha(s)` : "Carregando..."}
            </p>
          </div>
          <Button onClick={() => setCreating(true)}>
            <Plus className="size-4" /> Nova trilha
          </Button>
        </div>

        {/* Celular: a única ação é editar, então o card inteiro é o link */}
        <ul className="space-y-3 md:hidden">
          {trails?.length === 0 && (
            <li className="rounded-md border px-4 py-8 text-center text-sm text-muted-foreground">
              Nenhuma trilha ainda.
            </li>
          )}
          {trails?.map((trail) => (
            <li key={trail.id}>
              <Link
                href={`/admin/trilhas/${trail.id}`}
                className="flex items-center gap-3 rounded-lg border bg-card p-4 text-sm outline-none focus-visible:ring-3 focus-visible:ring-ring"
              >
                <span className="min-w-0 flex-1 space-y-2">
                  <span className="block font-medium wrap-anywhere">{trail.title}</span>
                  <span className="flex flex-wrap items-center gap-2 text-muted-foreground">
                    {trail.courseCount} curso(s)
                    <Badge variant={trail.published ? "default" : "secondary"}>
                      {trail.published ? "Publicada" : "Rascunho"}
                    </Badge>
                  </span>
                </span>
                <ChevronRight className="size-5 shrink-0 text-muted-foreground" />
              </Link>
            </li>
          ))}
        </ul>

        <div className="hidden overflow-x-auto rounded-md border md:block">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Título</TableHead>
                <TableHead>Cursos</TableHead>
                <TableHead>Status</TableHead>
                <TableHead className="text-right">Ações</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {trails?.length === 0 && (
                <TableRow>
                  <TableCell colSpan={4} className="py-8 text-center text-muted-foreground">
                    Nenhuma trilha ainda.
                  </TableCell>
                </TableRow>
              )}
              {trails?.map((trail) => (
                <TableRow key={trail.id}>
                  <TableCell className="font-medium">{trail.title}</TableCell>
                  <TableCell>{trail.courseCount}</TableCell>
                  <TableCell>
                    <Badge variant={trail.published ? "default" : "secondary"}>
                      {trail.published ? "Publicada" : "Rascunho"}
                    </Badge>
                  </TableCell>
                  <TableCell className="text-right">
                    <Link
                      href={`/admin/trilhas/${trail.id}`}
                      className={buttonVariants({ variant: "outline", size: "sm" })}
                    >
                      Editar
                    </Link>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </div>
      </main>

      {creating && (
        <TrailFormDialog
          onOpenChange={(open) => !open && setCreating(false)}
          onSaved={(trail) => router.push(`/admin/trilhas/${trail.id}`)}
        />
      )}
    </>
  );
}
