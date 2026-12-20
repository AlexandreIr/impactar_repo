import { api } from "@/lib/api";
import type { DeletionRequest, DeletionStatus } from "@/types/privacy";

export const privacyService = {
  // ---------------------------------------------------------------- titular
  async exportMyData(): Promise<Blob> {
    const { data } = await api.get<Blob>("/privacy/me/export", { responseType: "blob" });
    return data;
  },

  async deletionStatus(): Promise<DeletionStatus> {
    const { data } = await api.get<DeletionStatus>("/privacy/me/deletion-request");
    return data;
  },

  async requestDeletion(): Promise<DeletionStatus> {
    const { data } = await api.post<DeletionStatus>("/privacy/me/deletion-request");
    return data;
  },

  async cancelDeletion(): Promise<void> {
    await api.delete("/privacy/me/deletion-request");
  },

  // ---------------------------------------------------------------- admin
  async pendingRequests(): Promise<DeletionRequest[]> {
    const { data } = await api.get<DeletionRequest[]>("/admin/deletion-requests");
    return data;
  },

  /** Irreversível. */
  async complete(id: string): Promise<void> {
    await api.post(`/admin/deletion-requests/${id}/complete`);
  },
};
