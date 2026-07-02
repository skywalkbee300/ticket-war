import type { ButtonHTMLAttributes, ReactNode } from "react";
import { cn } from "@/shared/lib/cn";

type ButtonVariant = "primary" | "ghost" | "quiet" | "danger";

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  leftIcon?: ReactNode;
}

const baseClass =
  "inline-flex min-h-10 items-center justify-center gap-2 rounded-lg px-4 text-sm font-extrabold tracking-[-0.01em] transition disabled:cursor-not-allowed disabled:opacity-55";

const variantClass: Record<ButtonVariant, string> = {
  primary:
    "bg-brand-700 text-white shadow-sm hover:bg-brand-500",
  ghost:
    "border border-line-200 bg-white text-ink-900 shadow-sm hover:border-brand-100 hover:bg-brand-50 hover:text-brand-700",
  quiet: "bg-transparent text-ink-700 hover:bg-surface-100 hover:text-ink-900",
  danger:
    "border border-red-200 bg-red-50 text-red-700 hover:bg-red-100",
};

export function Button({
  variant = "primary",
  className,
  leftIcon,
  children,
  ...props
}: ButtonProps) {
  return (
    <button className={cn(baseClass, variantClass[variant], className)} {...props}>
      {leftIcon}
      {children}
    </button>
  );
}
