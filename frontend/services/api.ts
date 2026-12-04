import { NodeHealth, PeerDevice, Checkpoint, DistributionProgress, NodeSettings, TransferHistoryRecord } from "@/types";

// MEMBER 3: types for the received-files screen
export interface ReceivedFile {
  fileName: string;
  fileSize: number;
  lastModified: number;
}

export interface StorageInfo {
  downloadsDir: string;
  fileCount: number;
  totalBytes: number;
  usableSpaceBytes: number;
}

const getBaseUrl = () => {
  if (typeof window !== "undefined") {
    // Next dev server (port 3000) talks to the backend on 8080. The packaged app serves the UI
    // from the backend itself, so use the page's own port (lets a 2nd instance run on 8081).
    const { hostname, port } = window.location;
    const backendPort = port && port !== "3000" ? port : "8080";
    return process.env.NEXT_PUBLIC_BACKEND_URL || `http://${hostname}:${backendPort}`;
  }
  return process.env.NEXT_PUBLIC_BACKEND_URL || "http://localhost:8080";
};

export const api = {
  async getHealth(): Promise<NodeHealth> {
    const res = await fetch(`${getBaseUrl()}/api/v1/health`);
    if (!res.ok) throw new Error("Backend offline");
    return res.json();
  },

  async getDevices(): Promise<PeerDevice[]> {
    const res = await fetch(`${getBaseUrl()}/api/v1/devices`);
    if (!res.ok) throw new Error("Failed to fetch devices");
    return res.json();
  },

  async triggerDiscovery(): Promise<void> {
    await fetch(`${getBaseUrl()}/api/v1/devices/broadcast`, { method: "POST" });
  },

  async getCheckpoints(): Promise<Checkpoint[]> {
    const res = await fetch(`${getBaseUrl()}/api/v1/recovery/checkpoints`);
    if (!res.ok) throw new Error("Failed to fetch recovery checkpoints");
    return res.json();
  },

  async resumeCheckpoint(transferId: string): Promise<{ status: string; role: string; transferId: string }> {
    const res = await fetch(
      `${getBaseUrl()}/api/v1/recovery/checkpoints/${encodeURIComponent(transferId)}/resume`,
      { method: "POST" }
    );
    if (!res.ok) throw new Error("Resume failed");
    return res.json();
  },

  async sendFile(file: File, targetIp: string, targetPort: number, targetName: string) {
    const formData = new FormData();
    formData.append("file", file);
    formData.append("targetIp", targetIp);
    formData.append("targetPort", targetPort.toString());
    formData.append("targetName", targetName);

    const res = await fetch(`${getBaseUrl()}/api/v1/transfer/send`, {
      method: "POST",
      body: formData,
    });
    if (!res.ok) throw new Error("Transfer initialization failed");
    return res.json();
  },

  async startDistribution(file: File, targets: PeerDevice[]): Promise<{ distributionId: string }> {
    const formData = new FormData();
    formData.append("file", file);
    formData.append("targetsJson", JSON.stringify(targets));

    const res = await fetch(`${getBaseUrl()}/api/v1/distribution/start`, {
      method: "POST",
      body: formData,
    });
    if (!res.ok) throw new Error("Distribution initialization failed");
    return res.json();
  },

  async getDistributionProgress(id: string, signal: AbortSignal): Promise<DistributionProgress> {
    const res = await fetch(`${getBaseUrl()}/api/v1/distribution/${encodeURIComponent(id)}`, {
      signal,
      cache: "no-store",
    });
    if (!res.ok) throw new Error("Unable to load distribution progress");
    return res.json();
  },

  // ---- MEMBER 3: received files ----

  async getReceivedFiles(): Promise<ReceivedFile[]> {
    const res = await fetch(`${getBaseUrl()}/api/v1/files`);
    if (!res.ok) throw new Error("Failed to load received files");
    return res.json();
  },

  async deleteReceivedFile(fileName: string): Promise<void> {
    const res = await fetch(`${getBaseUrl()}/api/v1/files/${encodeURIComponent(fileName)}`, {
      method: "DELETE",
    });
    if (!res.ok) throw new Error("Failed to delete file");
  },

  // Used as a normal link: the browser downloads the file by itself
  getDownloadUrl(fileName: string): string {
    return `${getBaseUrl()}/api/v1/files/download/${encodeURIComponent(fileName)}`;
  },

  async getStorageInfo(): Promise<StorageInfo> {
    const res = await fetch(`${getBaseUrl()}/api/v1/files/storage-info`);
    if (!res.ok) throw new Error("Failed to load storage info");
    return res.json();
  },

  async getSettings(): Promise<NodeSettings> {
    const res = await fetch(`${getBaseUrl()}/api/v1/settings`);
    if (!res.ok) throw new Error("Failed to load settings");
    return res.json();
  },

  async updateSettings(payload: {
    nodeName: string;
    downloadsDir: string;
    chunkSizeBytes: number;
    requireConsent?: boolean;
  }): Promise<NodeSettings> {
    const res = await fetch(`${getBaseUrl()}/api/v1/settings`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || "Failed to update settings");
    return data;
  },

  async respondToTransferConsent(
    transferId: string,
    accepted: boolean
  ): Promise<{ transferId: string; accepted: boolean }> {
    const res = await fetch(
      `${getBaseUrl()}/api/v1/transfer/consent/${encodeURIComponent(transferId)}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ accepted }),
      }
    );
    if (!res.ok) throw new Error("Failed to submit transfer consent decision");
    return res.json();
  },

  async getTransferHistory(): Promise<TransferHistoryRecord[]> {
    const res = await fetch(`${getBaseUrl()}/api/v1/history`);
    if (!res.ok) throw new Error("Failed to load transfer history");
    return res.json();
  },

  async clearTransferHistory(): Promise<void> {
    const res = await fetch(`${getBaseUrl()}/api/v1/history`, { method: "DELETE" });
    if (!res.ok) throw new Error("Failed to clear transfer history");
  },
};