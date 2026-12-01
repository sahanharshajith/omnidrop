import { describe, it, expect, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { ResumeActionCard } from "@/components/ResumeActionCard";
import { IntegrityBadge } from "@/components/IntegrityBadge";
import type { Checkpoint } from "@/types";

const checkpoint: Checkpoint = {
  transferId: "xfer-resume-99",
  fileName: "lecture.mp4",
  fileSize: 1000,
  lastOffset: 250,
  lastChunkIndex: 4,
  expectedSha256: "ab".repeat(32),
  partFilePath: "/tmp/lecture.mp4.part",
  lastUpdatedTimestamp: 1,
  role: "RECEIVER",
  peerName: "Bob-Laptop",
};

describe("IntegrityBadge", () => {
  it("shows a pending SHA-256 check while the hash is known but not verified", () => {
    render(<IntegrityBadge sha256={"ab".repeat(32)} />);
    expect(screen.getByText("SHA-256 pending")).toHaveAttribute("data-integrity", "pending");
  });

  it("shows verified and failed states", () => {
    const { rerender } = render(<IntegrityBadge sha256="abc" verified />);
    expect(screen.getByText("SHA-256 verified")).toHaveAttribute("data-integrity", "verified");
    rerender(<IntegrityBadge sha256="abc" verified={false} />);
    expect(screen.getByText("SHA-256 failed")).toHaveAttribute("data-integrity", "failed");
  });
});

describe("ResumeActionCard", () => {
  it("shows the saved offset and resumes that transfer id", async () => {
    const onResume = vi.fn();
    render(<ResumeActionCard checkpoint={checkpoint} onResume={onResume} />);

    expect(screen.getByText("lecture.mp4")).toBeInTheDocument();
    expect(screen.getByText("Receiving")).toBeInTheDocument();
    expect(screen.getByText("SHA-256 pending")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: /resume transfer/i }));
    expect(onResume).toHaveBeenCalledWith("xfer-resume-99");
  });
});
