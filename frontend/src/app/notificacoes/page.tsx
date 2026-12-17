"use client";

import { useEffect, useState } from "react";
import { Bell } from "lucide-react";
import { toast } from "sonner";

import { AppHeader } from "@/components/app-header";
import { NoticeItem } from "@/components/notices/notice-item";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { getErrorMessage } from "@/lib/api";
import { markAllNoticesRead, markNoticeRead, useUnreadNotices } from "@/lib/unread-notices";
import { noticeService } from "@/services/notice-service";
import type { PageResponse } from "@/types/api";
import type { Notice } from "@/types/notice";

export default function NoticesPage() {
  const unread = useUnreadNotices();
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<Notice> | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    noticeService
      .list(page)
      .then((data) => {
        if (!cancelled) setResult(data);
      })
      .catch((error) => {
        if (!cancelled) toast.error(getErrorMessage(error));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page]);

  function goToPage(nextPage: number) {
    setLoading(true);
    setPage(nextPage);
  }

  /** null = todos. */
  function setRead(id: string | null) {
    setResult(
      (current) =>
        current && {
          ...current,
          content: current.content.map((item) => (id === null || item.id === id ? { ...item, read: true } : item)),
        },
    );
  }

  function handleSelect(notice: Notice) {
    if (notice.read) return;
    setRead(notice.id);
    markNoticeRead(notice.id).catch((error) => toast.error(getErrorMessage(error)));
  }

  async function handleMarkAll() {
    try {
      await markAllNoticesRead();
      setRead(null);
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  }

  const notices = result?.content ?? [];
  const totalPages = result?.totalPages ?? 0;

  return (
    <>
      <AppHeader title="Notificações" />
      <main className="mx-auto max-w-3xl space-y-6 px-4 py-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-xl font-semibold">Suas notificações</h2>
            <p className="text-sm text-muted-foreground">As lidas são apagadas depois de 90 dias.</p>
          </div>
          {unread > 0 && (
            <Button variant="outline" className="h-10 sm:h-8" onClick={handleMarkAll}>
              Marcar todas como lidas
            </Button>
          )}
        </div>

        {!result && loading && <p className="text-muted-foreground">Carregando...</p>}

        {result && notices.length === 0 && (
          <Card>
            <CardContent className="space-y-3 py-10 text-center">
              <Bell className="mx-auto size-10 text-muted-foreground" />
              <p className="text-muted-foreground">Você não tem notificações.</p>
            </CardContent>
          </Card>
        )}

        {notices.length > 0 && (
          <Card className={loading ? "py-0 opacity-60" : "py-0"}>
            <ul className="divide-y">
              {notices.map((notice) => (
                <li key={notice.id}>
                  <NoticeItem notice={notice} onSelect={handleSelect} />
                </li>
              ))}
            </ul>
          </Card>
        )}

        {totalPages > 1 && (
          <div className="flex items-center justify-end gap-2">
            <span className="text-sm text-muted-foreground">
              Página {page + 1} de {totalPages}
            </span>
            <Button
              variant="outline"
              className="h-10 sm:h-8"
              disabled={loading || page === 0}
              onClick={() => goToPage(page - 1)}
            >
              Anterior
            </Button>
            <Button
              variant="outline"
              className="h-10 sm:h-8"
              disabled={loading || page + 1 >= totalPages}
              onClick={() => goToPage(page + 1)}
            >
              Próxima
            </Button>
          </div>
        )}
      </main>
    </>
  );
}
