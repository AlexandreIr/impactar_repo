"use client";

import Link from "next/link";

import { formatRelativeTime } from "@/lib/relative-time";
import { cn } from "@/lib/utils";
import type { Notice } from "@/types/notice";

interface NoticeItemProps {
  notice: Notice;
  /** Chamado ao clicar (marca como lido; com link, também navega). */
  onSelect: (notice: Notice) => void;
}

/** Linha de um aviso, usada no sino e na página /notificacoes. */
export function NoticeItem({ notice, onSelect }: NoticeItemProps) {
  const className = cn(
    "flex min-h-10 w-full items-start gap-3 px-4 py-3 text-left text-sm transition-colors outline-none hover:bg-muted focus-visible:bg-muted focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-inset",
    !notice.read && "bg-secondary/50",
  );

  const content = (
    <>
      <span
        className={cn("mt-1.5 size-2 shrink-0 rounded-full", notice.read ? "bg-transparent" : "bg-action")}
        aria-hidden="true"
      />
      <span className="min-w-0 flex-1 space-y-0.5">
        <span className={cn("block wrap-anywhere", !notice.read && "font-medium")}>
          {!notice.read && <span className="sr-only">Não lida: </span>}
          {notice.title}
        </span>
        {notice.body && <span className="block wrap-anywhere text-muted-foreground">{notice.body}</span>}
        <time dateTime={notice.createdAt} className="block text-xs text-muted-foreground">
          {formatRelativeTime(notice.createdAt)}
        </time>
      </span>
    </>
  );

  return notice.link ? (
    <Link href={notice.link} className={className} onClick={() => onSelect(notice)}>
      {content}
    </Link>
  ) : (
    <button type="button" className={className} onClick={() => onSelect(notice)}>
      {content}
    </button>
  );
}
