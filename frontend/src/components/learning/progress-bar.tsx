import { cn } from "@/lib/utils";

interface ProgressBarProps {
  percent: number;
  /** Nome lido pelo leitor de tela (WCAG 4.1.2). Ex.: "Progresso no curso". */
  label?: string;
  className?: string;
}

export function ProgressBar({ percent, label = "Progresso", className }: ProgressBarProps) {
  const value = Math.max(0, Math.min(100, percent));
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuenow={value}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuetext={`${value}% concluído`}
      className={cn("h-2 w-full overflow-hidden rounded-full bg-muted", className)}
    >
      <div className="h-full rounded-full bg-progress transition-all" style={{ width: `${value}%` }} />
    </div>
  );
}
