import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { FileQueuePicker } from "@/components/FileQueuePicker";

describe("FileQueuePicker", () => {
  it("renders queued files with total count and supports removing or clearing", () => {
    const fileA = new File(["hello"], "notes.txt", { type: "text/plain" });
    const fileB = new File(["world!"], "slides.pdf", { type: "application/pdf" });
    const onAddFiles = vi.fn();
    const onRemoveFile = vi.fn();
    const onClearAll = vi.fn();

    render(
      <FileQueuePicker
        files={[fileA, fileB]}
        onAddFiles={onAddFiles}
        onRemoveFile={onRemoveFile}
        onClearAll={onClearAll}
      />
    );

    expect(screen.getByText(/2 queued/i)).toBeInTheDocument();
    expect(screen.getByText("notes.txt")).toBeInTheDocument();
    expect(screen.getByText("slides.pdf")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Remove notes.txt" }));
    expect(onRemoveFile).toHaveBeenCalledWith(0);

    fireEvent.click(screen.getByRole("button", { name: /Clear all/i }));
    expect(onClearAll).toHaveBeenCalledTimes(1);
  });

  it("dispatches added files when the user selects multiple files", () => {
    const fileA = new File(["a"], "a.bin");
    const fileB = new File(["bb"], "b.bin");
    const onAddFiles = vi.fn();

    render(
      <FileQueuePicker
        files={[]}
        onAddFiles={onAddFiles}
        onRemoveFile={vi.fn()}
        onClearAll={vi.fn()}
      />
    );

    const input = screen.getByLabelText("Select files to transfer") as HTMLInputElement;
    fireEvent.change(input, { target: { files: [fileA, fileB] } });

    expect(onAddFiles).toHaveBeenCalledWith([fileA, fileB]);
  });
});
