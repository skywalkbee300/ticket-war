import type { ButtonHTMLAttributes, ReactNode } from "react";
import { cn } from "@/shared/lib/cn";

type ButtonVariant = "primary" | "ghost" | "quiet" | "danger";

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  leftIcon?: ReactNode;
}

const baseClass =
  "inline-flex min-h-11 items-center justify-center gap-2 rounded-full px-5 text-sm font-extrabold tracking-[-0.01em] transition disabled:cursor-not-allowed disabled:opacity-55";

const variantClass: Record<ButtonVariant, string> = {
  primary:
    "bg-ink-900 text-white shadow-[0_14px_30px_rgba(22,18,15,0.22)] hover:-translate-y-0.5 hover:bg-brand-700",
  ghost:
    "border border-line-200 bg-white/80 text-ink-900 shadow-sm hover:-translate-y-0.5 hover:border-brand-100 hover:bg-brand-50",
  quiet: "bg-transparent text-ink-700 hover:bg-white/70 hover:text-ink-900",
  danger:
    "border border-red-200 bg-red-50 text-red-700 hover:-translate-y-0.5 hover:bg-red-100",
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
