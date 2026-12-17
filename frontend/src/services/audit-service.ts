import { api } from "@/lib/api";
import type { PageResponse } from "@/types/api";
import type { AuditEntry, AuditFilter } from "@/types/audit";

export const auditService = {
  async list(filter: AuditFilter, page: number): Promise<PageResponse<AuditEntry>> {
    const { data } = await api.get<PageResponse<AuditEntry>>("/admin/audit", {
      params: {
        category: filter.category || undefined,
        search: filter.search.trim() || undefined,
        from: filter.from || undefined,
        to: filter.to || undefined,
        page,
      },
    });
    return data;
  },
};
