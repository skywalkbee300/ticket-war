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
        "min-h-12 w-full rounded-2xl border bg-white/90 px-4 text-sm font-medium text-ink-900 outline-none transition",
        "placeholder:text-ink-500 focus:border-brand-500 focus:ring-4 focus:ring-brand-100",
        hasError ? "border-red-400 focus:ring-red-100" : "border-line-200",
        className
      )}
      {...props}
    />
  );
});
