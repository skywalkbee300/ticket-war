export interface TossWidgets {
  setAmount(amount: { currency: "KRW"; value: number }): Promise<void>;
  renderPaymentMethods(options: { selector: string; variantKey: string }): Promise<{ destroy(): Promise<void> }>;
  renderAgreement(options: { selector: string; variantKey: string }): Promise<{ destroy(): Promise<void> }>;
  requestPayment(options: { orderId: string; orderName: string; successUrl: string; failUrl: string }): Promise<void>;
}
declare global {
  interface Window {
    TossPayments?: (clientKey: string) => { widgets(options: { customerKey: string }): TossWidgets };
  }
}
let sdkPromise: Promise<NonNullable<Window["TossPayments"]>> | null = null;
export function loadTossSdk() {
  if (window.TossPayments) return Promise.resolve(window.TossPayments);
  if (!sdkPromise) {
    sdkPromise = new Promise<NonNullable<Window["TossPayments"]>>((resolve, reject) => {
      const script = document.createElement("script");
      script.src = "https://js.tosspayments.com/v2/standard";
      script.onload = () => window.TossPayments
        ? resolve(window.TossPayments) : reject(new Error("토스 결제창을 불러오지 못했습니다."));
      script.onerror = () => { script.remove(); reject(new Error("토스 결제 서버 연결을 확인해 주세요.")); };
      document.head.appendChild(script);
    }).catch((error: unknown) => { sdkPromise = null; throw error; });
  }
  return sdkPromise;
}
