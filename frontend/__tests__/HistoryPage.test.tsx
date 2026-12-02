import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import HistoryPage from "@/app/history/page";
import { api } from "@/services/api";

vi.mock("@/services/api", () => ({
  api: {
    getTransferHistory: vi.fn(),
    clearTransferHistory: vi.fn(),
  },
}));

describe("HistoryPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("renders records, filters by search/role, and clears history", async () => {
    vi.mocked(api.getTransferHistory).mockResolvedValue([
      {
        transferId: "t-1",
        role: "SENDER",
        fileName: "report.pdf",
        totalBytes: 2048,
        bytesTransferred: 2048,
        peerName: "Bob-Laptop",
        peerIp: "192.168.1.20",
        state: "COMPLETED",
        timestamp: 1731254400000,
      },
      {
        transferId: "t-2",
        role: "RECEIVER",
        fileName: "slides.pptx",
        totalBytes: 4096,
        bytesTransferred: 1024,
        peerIp: "192.168.1.30",
        state: "INTERRUPTED",
        timestamp: 1731254500000,
      },
    ]);
    vi.mocked(api.clearTransferHistory).mockResolvedValue(undefined);

    render(<HistoryPage />);

    expect(await screen.findByText("report.pdf")).toBeInTheDocument();
    expect(screen.getByText("slides.pptx")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Sent" }));
    expect(screen.getByText("report.pdf")).toBeInTheDocument();
    expect(screen.queryByText("slides.pptx")).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /Clear History/i }));
    await waitFor(() => {
      expect(api.clearTransferHistory).toHaveBeenCalledTimes(1);
    });
  });
});
