"use client";

import { useRef, useState } from "react";
import { Check, Copy } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import type { CreatedInvite } from "@/types/invite";

interface InviteLinkDialogProps {
  created: CreatedInvite;
  onClose: () => void;
}

/** Link do convite, exibido uma única vez (D10). Só fecha pelo botão, para não ser perdido sem querer. */
export function InviteLinkDialog({ created, onClose }: InviteLinkDialogProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [copied, setCopied] = useState(false);

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(created.link);
      setCopied(true);
    } catch {
      inputRef.current?.select();
      toast.error("Não foi possível copiar. O link está selecionado: use Ctrl+C.");
    }
  }

  return (
    <Dialog open onOpenChange={() => undefined}>
      <DialogContent className="sm:max-w-md" showCloseButton={false}>
        <DialogHeader>
          <DialogTitle>Convite criado</DialogTitle>
          <DialogDescription>
            Copie o link de &quot;{created.invite.label}&quot; agora. Ele <strong>não será exibido de novo</strong>; se
            perder, revogue o convite e crie outro.
          </DialogDescription>
        </DialogHeader>
        <div className="flex gap-2">
          <Input
            ref={inputRef}
            aria-label="Link do convite"
            className="h-10"
            readOnly
            value={created.link}
            onFocus={(event) => event.target.select()}
          />
          <Button type="button" className="h-10" onClick={handleCopy}>
            {copied ? <Check /> : <Copy />} {copied ? "Copiado" : "Copiar"}
          </Button>
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" className="h-10 sm:h-8" onClick={onClose}>
            {copied ? "Concluir" : "Fechar sem copiar"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
