export interface PeerDevice {
  deviceId: string;
  deviceName: string;
  ipAddress: string;
  tcpPort: number;
  httpPort: number;
  lastSeenTimestamp: number;
  active: boolean;
}

/** MEMBER 1: a peer as the UI tracks it; seenAt is this browser's clock at the last heartbeat. */
export interface LivePeer extends PeerDevice {
  seenAt: number;
}

export type TransferState =
  | 'PENDING'
  | 'CONNECTING'
  | 'TRANSFERRING'
  | 'PAUSED'
  | 'INTERRUPTED'
  | 'COMPLETED'
  | 'FAILED'
  | 'CANCELLED';

export interface TransferProgress {
  transferId: string;
  role: 'SENDER' | 'RECEIVER';
  peerName?: string;
  peerIp?: string;
  fileName: string;
  bytesTransferred: number;
  totalBytes: number;
  percentage: number;
  currentChunk: number;
  totalChunks: number;
  speedBytesPerSec: number;
  speedFormatted?: string;
  estimatedRemainingSeconds: number;
  state: TransferState;
  errorMessage?: string;
}

export interface Checkpoint {
  transferId: string;
  fileName: string;
  fileSize: number;
  lastOffset: number;
  lastChunkIndex: number;
  expectedSha256: string;
  partFilePath: string;
  lastUpdatedTimestamp: number;
  role?: "SENDER" | "RECEIVER" | string;
  peerIp?: string;
  peerTcpPort?: number;
  peerName?: string;
  sourceFilePath?: string;
}

export interface NodeHealth {
  status: string;
  nodeName: string;
  nodeId: string;
  httpPort?: number;
  tcpPort: number;
  udpPort: number;
  ipAddresses: string[];
  lanUrls?: string[];
  discoveryRunning?: boolean;
  discoveryError?: string | null;
  timestamp: number;
}

export interface WebSocketEvent<T = unknown> {
  type: string;
  timestamp: number;
  payload: T;
}

export interface DistributionProgress {
  distributionId: string;
  fileName: string;
  fileSize: number;
  totalReceivers: number;
  completedReceivers: number;
  failedReceivers: number;
  bytesTransferred: number;
  status: 'IN_PROGRESS' | 'SUCCESS' | 'FAILED' | 'PARTIAL_SUCCESS';
  receivers: {
    deviceId: string;
    deviceName: string;
    bytesTransferred: number;
    state: TransferState;
    errorMessage?: string;
  }[];
}

export interface NodeSettings {
  nodeName: string;
  nodeId: string;
  downloadsDir: string;
  checkpointsDir: string;
  chunkSizeBytes: number;
  requireConsent?: boolean;
  tcpPort: number;
  udpPort: number;
}

export interface TransferHistoryRecord {
  transferId: string;
  role: 'SENDER' | 'RECEIVER' | string;
  fileName: string;
  totalBytes: number;
  bytesTransferred: number;
  peerName?: string;
  peerIp?: string;
  state: TransferState;
  errorMessage?: string;
  timestamp: number;
}
