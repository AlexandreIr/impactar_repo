import * as React from "react"
import { cn } from "cn"

/** <select> nativo: no celular abre o seletor do próprio sistema. */
function NativeSelect({ className, ...props }: React.ComponentProps<"select">) {
  return (
    <select
      data-slot="native-select"
      className={cn(
        "h-10 w-full min-w-0 rounded-lg border border-input bg-card px-2.5 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50 md:h-8 md:text-sm",
        className
      )}
      {...props}
    />
  )
}

export { NativeSelect }
