"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { UserRound } from "lucide-react";

import { Logo } from "@/components/brand/logo";
import { LogoutButton } from "@/components/logout-button";
import { NoticeBell } from "@/components/notices/notice-bell";
import { homeFor } from "@/lib/auth";
import { NAV_BY_ROLE } from "@/lib/roles";
import { cn } from "@/lib/utils";
import { authService } from "@/services/auth-service";
import type { Me } from "@/types/auth";

export function AppHeader({ title }: { title: string }) {
  const pathname = usePathname();
  const [me, setMe] = useState<Me | null>(null);

  useEffect(() => {
    authService.me().then(setMe).catch(() => undefined);
  }, []);

  const navItems = me ? NAV_BY_ROLE[me.role] : [];

  return (
    <header className="border-b bg-card">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-x-6 gap-y-2 px-4 py-3">
        <div className="flex flex-wrap items-center gap-x-6 gap-y-2">
          <div className="flex items-center gap-4">
            <Link href={me ? homeFor(me.role) : "/"} aria-label="Início">
              <Logo size="sm" />
            </Link>
            <span className="h-8 w-px bg-border" aria-hidden="true" />
            <h1 className="text-lg font-semibold">{title}</h1>
          </div>
          {navItems.length > 1 && (
            <nav className="flex gap-1">
              {navItems.map((item) => (
                <Link
                  key={item.href}
                  href={item.href}
                  className={cn(
                    "rounded-md px-3 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-secondary hover:text-primary",
                    pathname.startsWith(item.href) && "bg-secondary font-medium text-primary",
                  )}
                >
                  {item.label}
                </Link>
              ))}
            </nav>
          )}
        </div>
        <div className="flex items-center gap-3">
          {me && <NoticeBell />}
          {me && (
            <Link
              href="/perfil"
              className={cn(
                "flex items-center gap-1.5 rounded-md px-2 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-muted hover:text-foreground",
                pathname.startsWith("/perfil") && "bg-muted text-foreground",
              )}
              title="Meu perfil"
            >
              <UserRound className="size-4" />
              <span className="hidden sm:inline">{me.name}</span>
              <span className="sm:hidden">Perfil</span>
            </Link>
          )}
          <LogoutButton />
        </div>
      </div>
    </header>
  );
}
