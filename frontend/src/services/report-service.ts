import { api } from "@/lib/api";
import { todayInSaoPaulo } from "@/lib/dates";
import { saveBlob } from "@/lib/download";
import type { Dashboard, ReportFilter } from "@/types/report";

/** Sem os filtros vazios: o axios não envia parâmetros undefined. */
function params(filter: ReportFilter) {
  return {
    directorateId: filter.directorateId ?? undefined,
    schoolId: filter.schoolId ?? undefined,
    trailId: filter.trailId ?? undefined,
  };
}

export const reportService = {
  /** certificateDays null = desde o início. */
  async dashboard(filter: ReportFilter, certificateDays: number | null): Promise<Dashboard> {
    const { data } = await api.get<Dashboard>("/admin/dashboard", {
      params: { ...params(filter), certificateDays: certificateDays ?? undefined },
    });
    return data;
  },

  async downloadProgress(filter: ReportFilter): Promise<void> {
    const { data } = await api.get<Blob>("/admin/reports/progress.csv", {
      params: params(filter),
      responseType: "blob",
    });
    saveBlob(data, `progresso-${todayInSaoPaulo()}.csv`);
  },
};
