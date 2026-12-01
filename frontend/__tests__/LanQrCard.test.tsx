import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { LanQrCard } from "@/components/LanQrCard";

describe("LanQrCard", () => {
  beforeEach(() => {
    Object.defineProperty(window, "location", {
      value: { port: "8080" },
      writable: true,
    });
  });

  it("renders QR code SVG and share URL for the primary IP", () => {
    render(<LanQrCard ipAddresses={["192.168.1.50"]} httpPort={8080} />);

    expect(screen.getByText("http://192.168.1.50:8080")).toBeInTheDocument();
    expect(screen.getByLabelText("QR code for http://192.168.1.50:8080")).toBeInTheDocument();
    expect(screen.queryByLabelText("Network Adapter IP")).not.toBeInTheDocument();
  });

  it("allows switching between multiple network adapter IPs", () => {
    render(<LanQrCard ipAddresses={["192.168.1.50", "10.0.0.12"]} httpPort={8080} />);

    const select = screen.getByLabelText("Network Adapter IP") as HTMLSelectElement;
    fireEvent.change(select, { target: { value: "10.0.0.12" } });

    expect(screen.getByText("http://10.0.0.12:8080")).toBeInTheDocument();
    expect(screen.getByLabelText("QR code for http://10.0.0.12:8080")).toBeInTheDocument();
  });

  it("copies the active share URL to clipboard", async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.assign(navigator, { clipboard: { writeText } });

    render(<LanQrCard ipAddresses={["192.168.1.50"]} httpPort={8080} />);

    fireEvent.click(screen.getByRole("button", { name: /Copy URL/i }));
    expect(writeText).toHaveBeenCalledWith("http://192.168.1.50:8080");
    expect(await screen.findByText("Copied")).toBeInTheDocument();
  });
});
