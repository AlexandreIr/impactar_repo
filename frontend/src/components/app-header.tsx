"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Menu, UserRound } from "lucide-react";

import { Logo } from "@/components/brand/logo";
import { LogoutButton } from "@/components/logout-button";
import { NoticeBell } from "@/components/notices/notice-bell";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { homeFor } from "@/lib/auth";
import { NAV_BY_ROLE, type NavItem } from "@/lib/roles";
import { cn } from "@/lib/utils";
import { authService } from "@/services/auth-service";
import type { Me } from "@/types/auth";

function isActive(item: NavItem, pathname: string): boolean {
  return (item.activeFor ?? [item.href]).some((path) => pathname.startsWith(path));
}

export function AppHeader({ title }: { title: string }) {
  const pathname = usePathname();
  const [me, setMe] = useState<Me | null>(null);

  useEffect(() => {
    authService.me().then(setMe).catch(() => undefined);
  }, []);

  const navItems = me ? NAV_BY_ROLE[me.role] : [];

  return (
    <header className="border-b bg-card">
      <div className="mx-auto flex max-w-6xl items-center justify-between gap-x-6 gap-y-2 px-4 py-2 group-has-data-[page=wide]/body:max-w-7xl md:flex-wrap md:py-3">
        <div className="flex items-center gap-x-6 gap-y-2 md:flex-wrap">
          <div className="flex items-center gap-4">
            <Link href={me ? homeFor(me.role) : "/"} aria-label="Início" className="flex min-h-10 items-center">
              <Logo size="sm" />
            </Link>
            <span className="hidden h-8 w-px bg-border md:block" aria-hidden="true" />
            {/* No celular o título da página já aparece logo abaixo; aqui fica só para o leitor de tela */}
            <h1 className="sr-only text-lg font-semibold md:not-sr-only">{title}</h1>
          </div>
          {navItems.length > 1 && (
            <nav className="hidden gap-1 md:flex" aria-label="Principal">
              {navItems.map((item) => (
                <Link
                  key={item.href}
                  href={item.href}
                  className={cn(
                    "rounded-md px-3 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-secondary hover:text-primary",
                    isActive(item, pathname) && "bg-secondary font-medium text-primary",
                  )}
                >
                  {item.label}
                </Link>
              ))}
            </nav>
          )}
        </div>

        <div className="ml-auto flex items-center gap-1 md:gap-3">
          {me && <NoticeBell />}
          {me && (
            <Link
              href="/perfil"
              className={cn(
                "hidden items-center gap-1.5 rounded-md px-2 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-muted hover:text-foreground md:flex",
                pathname.startsWith("/perfil") && "bg-muted text-foreground",
              )}
              title="Meu perfil"
            >
              <UserRound className="size-4" />
              <span className="max-w-48 truncate">{me.name}</span>
            </Link>
          )}
          <LogoutButton className="hidden md:inline-flex" />
          <MobileMenu me={me} pathname={pathname} />
        </div>
      </div>
    </header>
  );
}

function MobileMenu({ me, pathname }: { me: Me | null; pathname: string }) {
  const [open, setOpen] = useState(false);
  const navItems = me ? NAV_BY_ROLE[me.role] : [];

  const itemClassName = (active: boolean) =>
    cn(
      "flex min-h-11 items-center gap-2 rounded-md px-3 text-base outline-none hover:bg-secondary focus-visible:ring-2 focus-visible:ring-ring",
      active && "bg-secondary font-medium text-primary",
    );

  return (
    <Sheet open={open} onOpenChange={setOpen}>
      <SheetTrigger
        render={<Button variant="ghost" size="icon" className="md:hidden" />}
        aria-label="Abrir menu"
      >
        <Menu className="size-5" />
      </SheetTrigger>
      <SheetContent className="md:hidden">
        <SheetTitle className="flex min-h-6 items-center pr-10">Menu</SheetTitle>
        <nav className="flex flex-col gap-1" aria-label="Principal">
          {navItems.map((item) => {
            const active = isActive(item, pathname);
            return (
              <Link
                key={item.href}
                href={item.href}
                className={itemClassName(active)}
                aria-current={active ? "page" : undefined}
                onClick={() => setOpen(false)}
              >
                {item.label}
              </Link>
            );
          })}
        </nav>
        <div className="mt-auto space-y-3 border-t pt-4">
          {me && (
            <Link
              href="/perfil"
              className={itemClassName(pathname.startsWith("/perfil"))}
              onClick={() => setOpen(false)}
            >
              <UserRound className="size-5 shrink-0" />
              <span className="min-w-0 py-1">
                <span className="block leading-snug wrap-anywhere">{me.name}</span>
                <span className="block text-sm font-normal text-muted-foreground">Meu perfil</span>
              </span>
            </Link>
          )}
          <LogoutButton className="w-full" />
        </div>
      </SheetContent>
    </Sheet>
  );
}
