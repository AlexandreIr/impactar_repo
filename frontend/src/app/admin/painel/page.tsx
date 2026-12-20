"use client";

import { useEffect, useState, type ReactNode } from "react";
import Link from "next/link";
import { Download, History } from "lucide-react";
import { toast } from "sonner";

import { SchoolPicker } from "@/components/admin/school-picker";
import { AppHeader } from "@/components/app-header";
import { PageHeading } from "@/components/page-heading";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { getErrorMessage } from "@/lib/api";
import { cn } from "@/lib/utils";
import { reportService } from "@/services/report-service";
import { trailAdminService } from "@/services/trail-admin-service";
import { userService } from "@/services/user-service";
import type { Dashboard, TrailStats } from "@/types/report";
import type { TrailAdminSummary } from "@/types/trail";
import type { DirectorateOption, SchoolOption } from "@/types/user";

const PERIODS = [
  { value: "30", label: "Últimos 30 dias" },
  { value: "90", label: "Últimos 90 dias" },
  { value: "365", label: "Últimos 12 meses" },
  { value: "", label: "Desde o início" },
];

const number = new Intl.NumberFormat("pt-BR");

/** Colunas da trilha. As quatro últimas não se sobrepõem e somam os matriculados. */
const TRAIL_COLUMNS: { key: Exclude<keyof TrailStats, "id" | "title">; label: string }[] = [
  { key: "enrolled", label: "Matriculados" },
  { key: "assigned", label: "Atribuídos" },
  { key: "notStarted", label: "Não iniciados" },
  { key: "inProgress", label: "Em andamento" },
  { key: "late", label: "Atrasados" },
  { key: "completed", label: "Concluídos" },
];

function Stat({ label, value, hint }: { label: string; value: number; hint?: string }) {
  return (
    <Card>
      <CardContent className="flex h-full flex-col gap-1">
        <dt className="text-sm text-muted-foreground">{label}</dt>
        <dd className="text-2xl font-semibold">{number.format(value)}</dd>
        {hint && <dd className="text-xs text-muted-foreground">{hint}</dd>}
      </CardContent>
    </Card>
  );
}

function Section({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return (
    <section className="space-y-3">
      <div className="flex flex-col gap-2 sm:min-h-8 sm:flex-row sm:items-center sm:justify-between">
        <h3 className="text-base font-semibold">{title}</h3>
        {action}
      </div>
      {children}
    </section>
  );
}

export default function AdminDashboardPage() {
  const [directorates, setDirectorates] = useState<DirectorateOption[]>([]);
  const [trails, setTrails] = useState<TrailAdminSummary[]>([]);
  const [directorateId, setDirectorateId] = useState("");
  const [school, setSchool] = useState<SchoolOption | null>(null);
  const [trailId, setTrailId] = useState("");
  const [period, setPeriod] = useState("30");
  const [data, setData] = useState<Dashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [exporting, setExporting] = useState(false);

  useEffect(() => {
    Promise.all([userService.listDirectorates(), trailAdminService.list()])
      .then(([directorateList, trailList]) => {
        setDirectorates(directorateList);
        setTrails(
          trailList.filter((trail) => trail.published).sort((a, b) => a.title.localeCompare(b.title, "pt-BR")),
        );
      })
      .catch((error) => toast.error(getErrorMessage(error)));
  }, []);

  const schoolId = school?.id ?? null;

  useEffect(() => {
    let cancelled = false;
    reportService
      .dashboard(
        { directorateId: directorateId || null, schoolId, trailId: trailId || null },
        period ? Number(period) : null,
      )
      .then((result) => {
        if (cancelled) return;
        setData(result);
        setFailed(false);
      })
      .catch((error) => {
        if (cancelled) return;
        // Números de outro filtro na tela seriam lidos como se fossem deste
        setData(null);
        setFailed(true);
        toast.error(getErrorMessage(error));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [directorateId, schoolId, trailId, period, reloadKey]);

  async function handleExport() {
    setExporting(true);
    try {
      await reportService.downloadProgress({
        directorateId: directorateId || null,
        schoolId,
        trailId: trailId || null,
      });
    } catch {
      // A resposta de erro vem como Blob: não há mensagem legível para mostrar
      toast.error("Não foi possível gerar o arquivo. Tente novamente.");
    } finally {
      setExporting(false);
    }
  }

  const rowCount = data?.trails.reduce((total, trail) => total + trail.enrolled, 0) ?? 0;

  return (
    <>
      <AppHeader title="Administração" />
      <main className="mx-auto max-w-6xl space-y-8 px-4 py-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <PageHeading className="text-xl font-semibold">Painel</PageHeading>
            <p className="text-sm text-muted-foreground">Alunos com conta ativa e trilhas publicadas.</p>
          </div>
          <div className="space-y-1 sm:text-right">
            <div className="flex flex-col gap-2 sm:flex-row sm:justify-end">
              <Link href="/admin/painel/auditoria" className={buttonVariants({ variant: "outline" })}>
                <History /> Auditoria
              </Link>
              <Button variant="outline" onClick={handleExport} disabled={exporting || loading || rowCount === 0}>
                <Download /> {exporting ? "Gerando..." : "Exportar progresso (CSV)"}
              </Button>
            </div>
            <p className="text-xs text-muted-foreground sm:ml-auto sm:max-w-64">
              Contém dados pessoais: use só para a gestão da formação e não repasse o arquivo.
            </p>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          <div className="space-y-2">
            <Label htmlFor="directorate">Diretoria de ensino</Label>
            <NativeSelect
              id="directorate"
              value={directorateId}
              onChange={(event) => {
                setDirectorateId(event.target.value);
                setSchool(null); // a escola já define a diretoria: os dois juntos poderiam se contradizer
                setLoading(true);
              }}
            >
              <option value="">Todas</option>
              {directorates.map((directorate) => (
                <option key={directorate.id} value={directorate.id}>
                  {directorate.name}
                </option>
              ))}
            </NativeSelect>
          </div>
          <div className="space-y-2">
            <Label htmlFor="school">Escola</Label>
            <SchoolPicker
              id="school"
              value={school}
              placeholder="Todas (digite para buscar)"
              onChange={(next) => {
                setSchool(next);
                if (next) setDirectorateId("");
                setLoading(true);
              }}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="trail">Trilha</Label>
            <NativeSelect
              id="trail"
              value={trailId}
              onChange={(event) => {
                setTrailId(event.target.value);
                setLoading(true);
              }}
            >
              <option value="">Todas</option>
              {trails.map((trail) => (
                <option key={trail.id} value={trail.id}>
                  {trail.title}
                </option>
              ))}
            </NativeSelect>
          </div>
        </div>

        {!data && loading && <p className="text-muted-foreground">Carregando...</p>}
        {!data && !loading && failed && (
          <div className="space-y-3 rounded-md border bg-card px-4 py-8 text-center text-sm">
            <p className="text-muted-foreground">Não foi possível carregar o painel.</p>
            <Button
              variant="outline"
              onClick={() => {
                setLoading(true);
                setReloadKey((key) => key + 1);
              }}
            >
              Tentar de novo
            </Button>
          </div>
        )}

        {data && (
          <div className={cn("space-y-8", loading && "opacity-60")} aria-busy={loading}>
            <Section title={trailId ? "Alunos matriculados na trilha" : "Alunos"}>
              <dl className="grid grid-cols-2 gap-4 lg:grid-cols-4">
                <Stat label="Total" value={data.users.total} />
                <Stat label="Entraram nos últimos 30 dias" value={data.users.loggedInLast30Days} hint="Pelo último login" />
                <Stat label="Nunca entraram" value={data.users.neverLoggedIn} />
                <Stat label="Boas-vindas na fila" value={data.users.welcomeQueued} hint="E-mails de acesso a enviar" />
              </dl>
            </Section>

            <Section title="Trilhas">
              {data.trails.length === 0 ? (
                <p className="rounded-md border bg-card px-4 py-8 text-center text-sm text-muted-foreground">
                  Nenhuma trilha publicada.
                </p>
              ) : (
                <>
                  {/* Celular: cards */}
                  <ul className="space-y-3 md:hidden">
                    {data.trails.map((trail) => (
                      <li key={trail.id} className="space-y-3 rounded-md border bg-card p-4 text-sm">
                        <TrailLink trail={trail} />
                        <dl className="grid grid-cols-2 gap-x-4 gap-y-2">
                          {TRAIL_COLUMNS.map((column) => (
                            <div key={column.key} className="flex justify-between gap-2">
                              <dt className="text-muted-foreground">{column.label}</dt>
                              <dd className={cn("font-medium", isLate(column.key, trail) && "text-destructive")}>
                                {number.format(trail[column.key])}
                              </dd>
                            </div>
                          ))}
                        </dl>
                      </li>
                    ))}
                  </ul>

                  <div className="hidden rounded-md border bg-card md:block">
                    <Table>
                      <TableHeader>
                        <TableRow>
                          <TableHead>Trilha</TableHead>
                          {TRAIL_COLUMNS.map((column) => (
                            <TableHead key={column.key} className="text-right">
                              {column.label}
                            </TableHead>
                          ))}
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {data.trails.map((trail) => (
                          <TableRow key={trail.id}>
                            <TableCell className="whitespace-normal">
                              <TrailLink trail={trail} />
                            </TableCell>
                            {TRAIL_COLUMNS.map((column) => (
                              <TableCell
                                key={column.key}
                                className={cn(
                                  "text-right tabular-nums",
                                  isLate(column.key, trail) && "font-medium text-destructive",
                                )}
                              >
                                {number.format(trail[column.key])}
                              </TableCell>
                            ))}
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </div>
                  <p className="text-xs text-muted-foreground">
                    Atrasado: passou do prazo sem concluir, mesmo que não tenha começado.
                  </p>
                </>
              )}
            </Section>

            <Section
              title="Certificados emitidos"
              action={
                <NativeSelect
                  aria-label="Período dos certificados"
                  className="sm:w-44"
                  value={period}
                  onChange={(event) => {
                    setPeriod(event.target.value);
                    setLoading(true);
                  }}
                >
                  {PERIODS.map((item) => (
                    <option key={item.value} value={item.value}>
                      {item.label}
                    </option>
                  ))}
                </NativeSelect>
              }
            >
              <dl className="grid grid-cols-2 gap-4 lg:grid-cols-4">
                <Stat label="De cursos" value={data.certificates.courses} />
                <Stat label="De trilhas" value={data.certificates.trails} />
              </dl>
            </Section>
          </div>
        )}
      </main>
    </>
  );
}

function isLate(key: keyof TrailStats, trail: TrailStats): boolean {
  return key === "late" && trail.late > 0;
}

function TrailLink({ trail }: { trail: TrailStats }) {
  return (
    <Link href={`/admin/trilhas/${trail.id}`} className="inline-flex min-h-10 items-center font-medium wrap-anywhere hover:underline md:inline md:min-h-0">
      {trail.title}
    </Link>
  );
}
