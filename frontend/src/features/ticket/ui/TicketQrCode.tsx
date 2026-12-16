import { useMemo } from "react";
import { createQrCodeMatrix, createQrCodeSvgPath } from "@/features/ticket/model/qr-code";

interface TicketQrCodeProps {
  value: string;
  label?: string;
  size?: number;
  className?: string;
}

export function TicketQrCode({
  value,
  label = "모바일 입장 QR 코드",
  size = 220,
  className = "",
}: TicketQrCodeProps) {
  const qr = useMemo(() => {
    try {
      const matrix = createQrCodeMatrix(value);
      return {
        matrix,
        path: createQrCodeSvgPath(matrix),
      };
    } catch {
      return null;
    }
  }, [value]);

  if (!qr) {
    return (
      <div
        role="img"
        aria-label={`${label} 생성 실패`}
        className={`rounded-2xl border border-orange-200 bg-orange-50 p-4 text-center text-sm text-orange-800 ${className}`}
      >
        QR을 표시하지 못했습니다. 티켓을 다시 열거나 현장 안내에 문의해 주세요.
      </div>
    );
  }

  const viewBoxSize = qr.matrix.size + 8;

  return (
    <svg
      role="img"
      aria-label={label}
      width={size}
      height={size}
      viewBox={`0 0 ${viewBoxSize} ${viewBoxSize}`}
      className={className}
      shapeRendering="crispEdges"
    >
      <rect width={viewBoxSize} height={viewBoxSize} fill="white" />
      <path d={qr.path} fill="currentColor" />
    </svg>
  );
}
