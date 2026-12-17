"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Bell } from "lucide-react";
import { toast } from "sonner";

import { NoticeItem } from "@/components/notices/notice-item";
import { Button } from "@/components/ui/button";
import { Popover, PopoverContent, PopoverTitle, PopoverTrigger } from "@/components/ui/popover";
import { getErrorMessage } from "@/lib/api";
import { markAllNoticesRead, markNoticeRead, refreshUnreadNotices, useUnreadNotices } from "@/lib/unread-notices";
import { noticeService } from "@/services/notice-service";
import type { Notice } from "@/types/notice";

const REFRESH_INTERVAL_MS = 2 * 60 * 1000;

/** Sino do cabeçalho: contador atualizado ao navegar, ao voltar para a aba e a cada 2 min (D15). */
export function NoticeBell() {
  const pathname = usePathname();
  const unread = useUnreadNotices();
  const [open, setOpen] = useState(false);
  const [notices, setNotices] = useState<Notice[] | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    void refreshUnreadNotices();
  }, [pathname]);

  useEffect(() => {
    // Aba em segundo plano não consulta o servidor.
    const refreshIfVisible = () => {
      if (document.visibilityState === "visible") void refreshUnreadNotices();
    };
    const timer = window.setInterval(refreshIfVisible, REFRESH_INTERVAL_MS);
    document.addEventListener("visibilitychange", refreshIfVisible);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", refreshIfVisible);
    };
  }, []);

  function handleOpenChange(next: boolean) {
    setOpen(next);
    if (!next) return;
    setFailed(false);
    void refreshUnreadNotices();
    noticeService
      .list()
      .then((page) => setNotices(page.content))
      .catch(() => setFailed(true));
  }

  function handleSelect(notice: Notice) {
    if (notice.link) setOpen(false);
    if (notice.read) return;
    setNotices((current) => current?.map((item) => (item.id === notice.id ? { ...item, read: true } : item)) ?? null);
    markNoticeRead(notice.id).catch(() => undefined);
  }

  async function handleMarkAll() {
    try {
      await markAllNoticesRead();
      setNotices((current) => current?.map((item) => ({ ...item, read: true })) ?? null);
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  }

  return (
    <Popover open={open} onOpenChange={handleOpenChange}>
      <PopoverTrigger
        render={<Button variant="ghost" className="relative size-10" />}
        aria-label={unread > 0 ? `Notificações: ${unread} não lida(s)` : "Notificações"}
      >
        <Bell className="size-5" />
        {unread > 0 && (
          <span
            className="absolute top-0.5 right-0.5 flex h-4.5 min-w-4.5 items-center justify-center rounded-full bg-action px-1 text-[0.7rem] leading-none font-semibold text-action-foreground"
            aria-hidden="true"
          >
            {unread > 99 ? "99+" : unread}
          </span>
        )}
      </PopoverTrigger>

      <PopoverContent align="end" className="flex max-h-[min(32rem,var(--available-height))] w-96 flex-col overflow-hidden">
        <div className="flex min-h-12 items-center justify-between gap-2 border-b px-4 py-2">
          <PopoverTitle>Notificações</PopoverTitle>
          {unread > 0 && (
            <Button variant="link" className="h-10 px-0" onClick={handleMarkAll}>
              Marcar todas como lidas
            </Button>
          )}
        </div>

        <div className="min-h-0 flex-1 overflow-y-auto">
          {failed && (
            <p className="px-4 py-8 text-center text-muted-foreground">
              Não foi possível carregar as notificações. Feche e abra de novo.
            </p>
          )}
          {!failed && !notices && <p className="px-4 py-8 text-center text-muted-foreground">Carregando...</p>}
          {!failed && notices?.length === 0 && (
            <p className="px-4 py-8 text-center text-muted-foreground">Você não tem notificações.</p>
          )}
          {!failed && notices && notices.length > 0 && (
            <ul className="divide-y">
              {notices.map((notice) => (
                <li key={notice.id}>
                  <NoticeItem notice={notice} onSelect={handleSelect} />
                </li>
              ))}
            </ul>
          )}
        </div>

        <Link
          href="/notificacoes"
          onClick={() => setOpen(false)}
          className="flex min-h-10 items-center justify-center border-t px-4 py-2 font-medium text-primary outline-none hover:bg-muted focus-visible:bg-muted"
        >
          Ver todas
        </Link>
      </PopoverContent>
    </Popover>
  );
}
