import { forwardRef, type InputHTMLAttributes } from "react";
import { cn } from "@/shared/lib/cn";

interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  hasError?: boolean;
}

export const Input = forwardRef<HTMLInputElement, InputProps>(function Input(
  { className, hasError = false, ...props },
  ref
) {
  return (
    <input
      ref={ref}
      className={cn(
        "h-11 w-full rounded-xl border bg-white px-3 text-sm text-ink-900 outline-none transition",
        "placeholder:text-slate-400 focus:ring-2 focus:ring-brand-100",
        hasError ? "border-red-400 focus:ring-red-100" : "border-line-200",
        className
      )}
      {...props}
    />
  );
});
