import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { IncomingTransferModal } from "@/components/IncomingTransferModal";
import { useWebSocket } from "@/hooks/useWebSocket";
import { api } from "@/services/api";

vi.mock("@/hooks/useWebSocket", () => ({
  useWebSocket: vi.fn(),
}));

vi.mock("@/services/api", () => ({
  api: {
    respondToTransferConsent: vi.fn(),
  },
}));

describe("IncomingTransferModal", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("renders Accept and Decline buttons on TRANSFER_OFFER and submits decision", async () => {
    vi.mocked(useWebSocket).mockReturnValue({
      isConnected: true,
      lastMessage: {
        type: "TRANSFER_OFFER",
        timestamp: 1731254400000,
        payload: {
          transferId: "xfer-offer-1",
          role: "RECEIVER",
          peerIp: "192.168.1.44",
          fileName: "exam-notes.pdf",
          bytesTransferred: 0,
          totalBytes: 4096,
          percentage: 0,
          currentChunk: 0,
          totalChunks: 1,
          speedBytesPerSec: 0,
          estimatedRemainingSeconds: 0,
          state: "PENDING",
        },
      },
    });
    vi.mocked(api.respondToTransferConsent).mockResolvedValue({
      transferId: "xfer-offer-1",
      accepted: true,
    });

    render(<IncomingTransferModal />);

    expect(screen.getByText("Incoming file request")).toBeInTheDocument();
    expect(screen.getByText("exam-notes.pdf")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Accept" }));

    await waitFor(() => {
      expect(api.respondToTransferConsent).toHaveBeenCalledWith("xfer-offer-1", true);
    });
  });
});
