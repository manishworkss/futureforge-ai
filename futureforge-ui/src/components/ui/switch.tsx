import { Switch as SwitchPrimitive } from "@base-ui/react/switch"

import { cn } from "@/lib/utils"

function Switch({
  className,
  size = "default",
  ...props
}: SwitchPrimitive.Root.Props & {
  size?: "sm" | "default"
}) {
  return (
    <SwitchPrimitive.Root
      data-slot="switch"
      data-size={size}
      className={cn(
        "peer group/switch relative inline-flex shrink-0 cursor-pointer items-center rounded-full border-0 p-0.5 transition-colors duration-200 ease-in-out outline-none",
        "bg-slate-200 hover:bg-slate-300 data-[checked]:bg-cyan-600 data-[checked]:hover:bg-cyan-700",
        "focus-visible:ring-2 focus-visible:ring-cyan-500/40 focus-visible:ring-offset-2",
        "aria-invalid:ring-2 aria-invalid:ring-destructive/30",
        "data-[disabled]:cursor-not-allowed data-[disabled]:opacity-50",
        "data-[size=default]:h-5 data-[size=default]:w-9 data-[size=sm]:h-4 data-[size=sm]:w-7",
        className
      )}
      {...props}
    >
      <SwitchPrimitive.Thumb
        data-slot="switch-thumb"
        className={cn(
          "pointer-events-none block rounded-full bg-white shadow-sm ring-0 transition-transform duration-200 ease-in-out",
          "translate-x-0",
          "group-data-[size=default]/switch:h-4 group-data-[size=default]/switch:w-4 group-data-[size=default]/switch:data-[checked]:translate-x-4",
          "group-data-[size=sm]/switch:h-3 group-data-[size=sm]/switch:w-3 group-data-[size=sm]/switch:data-[checked]:translate-x-3"
        )}
      />
    </SwitchPrimitive.Root>
  )
}

export { Switch }
