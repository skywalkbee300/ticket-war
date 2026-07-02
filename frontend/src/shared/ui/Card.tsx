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
    <section className={cn("soft-panel p-5 md:p-6", className)}>
      <h2 className="text-lg font-black tracking-[-0.03em] text-ink-900">{title}</h2>
      {description ? <p className="mt-2 text-sm leading-6 text-ink-700">{description}</p> : null}
      {children ? <div className="mt-5">{children}</div> : null}
    </section>
  );
}
