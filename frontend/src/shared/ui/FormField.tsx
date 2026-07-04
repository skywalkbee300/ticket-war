import type { ReactNode } from "react";
import { cn } from "@/shared/lib/cn";

interface FormFieldProps {
  label: string;
  htmlFor: string;
  error?: string | null;
  helperText?: string;
  children: ReactNode;
}

export function FormField({ label, htmlFor, error, helperText, children }: FormFieldProps) {
  return (
    <div className="space-y-2">
      <label htmlFor={htmlFor} className="block text-sm font-extrabold text-ink-900">
        {label}
      </label>
      <div>{children}</div>
      <p className={cn("text-xs leading-5", error ? "text-red-600" : "text-ink-600")}>
        {error ?? helperText ?? " "}
      </p>
    </div>
  );
}
