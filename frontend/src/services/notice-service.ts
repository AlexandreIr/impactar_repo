import { api } from "@/lib/api";
import type { PageResponse } from "@/types/api";
import type { Notice } from "@/types/notice";

export const noticeService = {
  /** 20 por página, mais novos primeiro. */
  async list(page = 0): Promise<PageResponse<Notice>> {
    const { data } = await api.get<PageResponse<Notice>>("/notices", { params: { page } });
    return data;
  },

  async unreadCount(): Promise<number> {
    const { data } = await api.get<{ count: number }>("/notices/unread-count");
    return data.count;
  },

  async markRead(id: string): Promise<void> {
    await api.post(`/notices/${id}/read`);
  },

  async markAllRead(): Promise<void> {
    await api.post("/notices/read-all");
  },
};
