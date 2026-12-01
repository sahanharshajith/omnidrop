"use client";

import { useEffect, useState } from "react";
import { Checkpoint } from "@/types";
import { api } from "@/services/api";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { InterruptedTransfersList } from "@/components/InterruptedTransfersList";
import { RefreshCw, Info } from "lucide-react";

export default function RecoveryPage() {
  const [checkpoints, setCheckpoints] = useState<Checkpoint[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [resumingId, setResumingId] = useState<string | null>(null);
  const [errorId, setErrorId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadCheckpoints = async () => {
    setIsLoading(true);
    try {
      const data = await api.getCheckpoints();
      setCheckpoints(data);
    } catch (e) {
      console.warn("Failed fetching checkpoints:", e);
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    loadCheckpoints();
  }, []);

  const resume = async (transferId: string) => {
    setResumingId(transferId);
    setError(null);
    setErrorId(null);
    try {
      await api.resumeCheckpoint(transferId);
      window.setTimeout(loadCheckpoints, 1500);
    } catch (e) {
      setErrorId(transferId);
      setError(e instanceof Error ? e.message : "Resume failed");
    } finally {
      setResumingId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center space-x-2">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Transfer Recovery & Resumption</h1>
            <Badge variant="default" className="text-xs">Member 5 (Recovery)</Badge>
          </div>
          <p className="text-xs sm:text-sm text-slate-500">
            Resumes interrupted file transfers from saved byte offsets without retransmitting previously received chunks.
          </p>
        </div>

        <Button variant="outline" size="sm" onClick={loadCheckpoints} className="text-xs font-semibold">
          <RefreshCw className="mr-2 h-3.5 w-3.5" /> Refresh Checkpoints
        </Button>
      </div>

      <div className="rounded-xl border border-indigo-100 bg-indigo-50/70 p-4 text-xs text-indigo-900 flex items-start space-x-3">
        <Info className="h-4 w-4 text-indigo-600 shrink-0 mt-0.5" />
        <div>
          <span className="font-semibold">Byte-Level Resumption & Integrity:</span> Checkpoints record byte offsets written to disk. Resume sends a <span className="font-mono">RESUME_REQ</span> frame, and the sender positions its stream with Java NIO <span className="font-mono">FileChannel.position()</span>. When complete, SHA-256 verifies that no bits were corrupted.
        </div>
      </div>

      <div className="space-y-4">
        <h3 className="text-base font-bold text-slate-900">Interrupted Transfers on This Node</h3>
        {isLoading && checkpoints.length === 0 ? (
          <p className="text-xs text-slate-500">Loading checkpoints...</p>
        ) : (
          <InterruptedTransfersList
            checkpoints={checkpoints}
            onResume={resume}
            resumingId={resumingId}
            errorId={errorId}
            error={error}
          />
        )}
      </div>
    </div>
  );
}
