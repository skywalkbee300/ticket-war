import type { ReactNode } from "react";
import { cn } from "@/shared/lib/cn";

interface CardProps {
  title: string;
  description?: string;
  children?: ReactNode;
  className?: string;
}

export function Card({ title, description, children, className }: CardProps) {
  return (
    <section className={cn("rounded-2xl border border-line-200 bg-white p-6 shadow-sm", className)}>
      <h2 className="text-lg font-semibold tracking-tight text-ink-900">{title}</h2>
      {description ? <p className="mt-2 text-sm text-ink-700">{description}</p> : null}
      {children ? <div className="mt-5">{children}</div> : null}
    </section>
  );
}
