interface AdminFeedbackProps {
  errorMessage?: string | null;
  notice?: string | null;
  className?: string;
}

export function AdminFeedback({ errorMessage, notice, className = "" }: AdminFeedbackProps) {
  if (!errorMessage && !notice) {
    return null;
  }

  const containerClassName = ["space-y-2", className].filter(Boolean).join(" ");

  return (
    <div className={containerClassName}>
      {errorMessage ? (
        <p className="rounded-xl border border-red-100 bg-red-50 p-3 text-sm text-red-700">
          {errorMessage}
        </p>
      ) : null}
      {notice ? (
        <p className="rounded-xl border border-blue-100 bg-blue-50 p-3 text-sm text-blue-700">
          {notice}
        </p>
      ) : null}
    </div>
  );
}
