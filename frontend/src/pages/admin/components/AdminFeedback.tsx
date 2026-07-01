interface AdminFeedbackProps {
  errorMessage?: string | null;
  notice?: string | null;
  className?: string;
}

export function AdminFeedback({ errorMessage, notice, className = "" }: AdminFeedbackProps) {
  if (!errorMessage && !notice) {
    return null;
  }

  return (
    <div className={className}>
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
