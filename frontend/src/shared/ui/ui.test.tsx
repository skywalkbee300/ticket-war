import { createRef } from "react";
import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import { Button } from "./Button";
import { Card } from "./Card";
import { FormField } from "./FormField";
import { Input } from "./Input";

describe("shared ui", () => {
  it("renders Button with variant class and icon", () => {
    render(
      <Button variant="ghost" leftIcon={<span data-testid="icon">*</span>}>
        확인
      </Button>
    );

    const button = screen.getByRole("button", { name: /확인/ });
    expect(button.className).toContain("border-line-200");
    expect(screen.getByTestId("icon")).toBeTruthy();
  });

  it("renders Card title/description/children conditionally", () => {
    const { rerender } = render(
      <Card title="제목" description="설명">
        <p>본문</p>
      </Card>
    );

    expect(screen.getByText("제목")).toBeTruthy();
    expect(screen.getByText("설명")).toBeTruthy();
    expect(screen.getByText("본문")).toBeTruthy();

    rerender(<Card title="제목-2" />);
    expect(screen.getByText("제목-2")).toBeTruthy();
    expect(screen.queryByText("설명")).toBeNull();
  });

  it("renders FormField helper text and error text", () => {
    const { rerender } = render(
      <FormField label="이메일" htmlFor="email" helperText="도움말">
        <input id="email" />
      </FormField>
    );

    expect(screen.getByText("이메일")).toBeTruthy();
    expect(screen.getByText("도움말").className).toContain("text-ink-600");

    rerender(
      <FormField label="이메일" htmlFor="email" error="에러 발생">
        <input id="email" />
      </FormField>
    );

    expect(screen.getByText("에러 발생").className).toContain("text-red-600");
  });

  it("forwards ref and applies error style in Input", () => {
    const ref = createRef<HTMLInputElement>();
    render(<Input ref={ref} id="password" hasError placeholder="비밀번호" />);

    const input = screen.getByPlaceholderText("비밀번호");
    expect(input.className).toContain("border-red-400");
    expect(ref.current).toBeInstanceOf(HTMLInputElement);
  });
});
