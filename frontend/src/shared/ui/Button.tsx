import type { ButtonHTMLAttributes, ReactNode } from "react";
import { cn } from "@/shared/lib/cn";

type ButtonVariant = "primary" | "ghost";

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  leftIcon?: ReactNode;
}

const baseClass =
  "inline-flex h-10 items-center justify-center gap-2 rounded-xl px-4 text-sm font-medium transition disabled:cursor-not-allowed disabled:opacity-60";

const variantClass: Record<ButtonVariant, string> = {
  primary: "bg-brand-500 text-white shadow-sm hover:bg-brand-700",
  ghost: "border border-line-200 bg-white text-ink-900 hover:bg-slate-100",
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
