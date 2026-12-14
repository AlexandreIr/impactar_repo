import { api } from "@/lib/api";
import type { ImportPreview, ImportType, OrganizationImportResult, UserImportResult } from "@/types/import";

/**
 * Importação CSV (S2-02). O Content-Type multipart é obrigatório: com o padrão do cliente
 * (application/json), o axios converteria o FormData em JSON.
 */
function upload<T>(url: string, file: File): Promise<T> {
  const form = new FormData();
  form.append("file", file);
  return api.post<T>(url, form, { headers: { "Content-Type": "multipart/form-data" } }).then(({ data }) => data);
}

export const importService = {
  /** Baixa o modelo pelo axios (renova a sessão se o JWT tiver expirado). */
  async downloadTemplate(type: ImportType): Promise<void> {
    const { data } = await api.get<Blob>(`/admin/imports/templates/${type}`, { responseType: "blob" });
    const url = URL.createObjectURL(data);
    const link = document.createElement("a");
    link.href = url;
    link.download = type === "organization" ? "modelo-estrutura.csv" : "modelo-usuarios.csv";
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  },

  preview(type: ImportType, file: File): Promise<ImportPreview> {
    return upload<ImportPreview>(`/admin/imports/${type}/preview`, file);
  },

  confirmOrganization(file: File): Promise<OrganizationImportResult> {
    return upload<OrganizationImportResult>("/admin/imports/organization/confirm", file);
  },

  confirmUsers(file: File): Promise<UserImportResult> {
    return upload<UserImportResult>("/admin/imports/users/confirm", file);
  },
};
