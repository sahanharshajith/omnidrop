import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import SettingsPage from "@/app/settings/page";
import { api } from "@/services/api";

vi.mock("@/services/api", () => ({
  api: {
    getSettings: vi.fn(),
    updateSettings: vi.fn(),
  },
}));

describe("SettingsPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("loads current node settings and saves updated preferences", async () => {
    vi.mocked(api.getSettings).mockResolvedValue({
      nodeName: "OmniDrop-Node",
      nodeId: "node-123",
      downloadsDir: "downloads",
      checkpointsDir: "checkpoints",
      chunkSizeBytes: 65536,
      tcpPort: 9090,
      udpPort: 8888,
    });

    vi.mocked(api.updateSettings).mockResolvedValue({
      nodeName: "Alice-Laptop",
      nodeId: "node-123",
      downloadsDir: "downloads/custom",
      checkpointsDir: "checkpoints",
      chunkSizeBytes: 131072,
      tcpPort: 9090,
      udpPort: 8888,
    });

    render(<SettingsPage />);

    const nameInput = (await screen.findByLabelText("Device Display Name")) as HTMLInputElement;
    expect(nameInput.value).toBe("OmniDrop-Node");

    fireEvent.change(nameInput, { target: { value: "Alice-Laptop" } });
    fireEvent.change(screen.getByLabelText("Downloads Directory"), {
      target: { value: "downloads/custom" },
    });
    fireEvent.change(screen.getByLabelText("TCP Streaming Chunk Size"), {
      target: { value: "131072" },
    });

    fireEvent.click(screen.getByRole("button", { name: /Save Settings/i }));

    await waitFor(() => {
      expect(api.updateSettings).toHaveBeenCalledWith({
        nodeName: "Alice-Laptop",
        downloadsDir: "downloads/custom",
        chunkSizeBytes: 131072,
        requireConsent: false,
      });
    });

    expect(
      await screen.findByText("Node settings updated and broadcast to nearby peers.")
    ).toBeInTheDocument();
  });
});
