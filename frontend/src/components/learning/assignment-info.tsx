import { Badge } from "@/components/ui/badge";
import { formatDateOnly } from "@/lib/dates";
import type { TrailAssignmentInfo } from "@/types/learning";
import type { AssignmentStatus } from "@/types/trail";

const STATUS_LABELS: Record<AssignmentStatus, string> = {
  EM_DIA: "Em dia",
  ATRASADA: "Atrasada",
  CONCLUIDA: "Concluída",
};

const STATUS_VARIANTS: Record<AssignmentStatus, "outline" | "destructive" | "secondary"> = {
  EM_DIA: "outline",
  ATRASADA: "destructive",
  CONCLUIDA: "secondary",
};

export function AssignmentStatusBadge({ status }: { status: AssignmentStatus }) {
  return <Badge variant={STATUS_VARIANTS[status]}>{STATUS_LABELS[status]}</Badge>;
}

/** Selo e prazo da trilha obrigatória (card e página da trilha). */
export function AssignmentInfo({ assignment }: { assignment: TrailAssignmentInfo }) {
  return (
    <div className="flex flex-wrap items-center gap-2 text-sm">
      {assignment.status === "EM_DIA" ? (
        <Badge variant="outline">Obrigatória</Badge>
      ) : (
        <AssignmentStatusBadge status={assignment.status} />
      )}
      {assignment.dueDate && assignment.status !== "CONCLUIDA" && (
        <span className={assignment.status === "ATRASADA" ? "text-destructive" : "text-muted-foreground"}>
          Prazo: {formatDateOnly(assignment.dueDate)}
        </span>
      )}
    </div>
  );
}
