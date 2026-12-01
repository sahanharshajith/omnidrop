"use client";

import { Checkpoint } from "@/types";
import { Button } from "@/components/ui/button";
import { Card, CardHeader, CardTitle, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Progress } from "@/components/ui/progress";
import { IntegrityBadge } from "@/components/IntegrityBadge";
import { formatBytes } from "@/lib/utils";
import { FileWarning, Play } from "lucide-react";

interface ResumeActionCardProps {
  checkpoint: Checkpoint;
  onResume: (transferId: string) => void;
  isResuming?: boolean;
  error?: string | null;
}

/**
 * MEMBER 5: one interrupted transfer, with the saved offset and a Resume action.
 */
export function ResumeActionCard({ checkpoint, onResume, isResuming, error }: ResumeActionCardProps) {
  const total = checkpoint.fileSize > 0 ? checkpoint.fileSize : 0;
  const percentage = total > 0 ? Math.min(100, (checkpoint.lastOffset / total) * 100) : 0;
  const roleLabel = checkpoint.role === "SENDER" ? "Sending" : "Receiving";

  return (
    <Card className="border-amber-200 bg-white">
      <CardHeader className="pb-3">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center space-x-2.5 min-w-0">
            <FileWarning className="h-5 w-5 text-amber-500 shrink-0" />
            <div className="min-w-0">
              <CardTitle className="text-sm font-bold text-slate-900 truncate">
                {checkpoint.fileName}
              </CardTitle>
              <p className="text-[11px] font-mono text-slate-400 truncate">
                ID: {checkpoint.transferId.substring(0, 12)}
                {checkpoint.peerName ? ` · ${checkpoint.peerName}` : ""}
              </p>
            </div>
          </div>
          <Badge variant="warning">Partial ({percentage.toFixed(0)}%)</Badge>
        </div>
      </CardHeader>
      <CardContent className="space-y-3">
        <div className="space-y-1">
          <div className="flex justify-between text-xs text-slate-600 font-medium">
            <span>{formatBytes(checkpoint.lastOffset)} saved</span>
            <span>{formatBytes(checkpoint.fileSize)} total</span>
          </div>
          <Progress value={percentage} indicatorClassName="bg-amber-500" />
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Badge variant="outline">{roleLabel}</Badge>
          <IntegrityBadge sha256={checkpoint.expectedSha256} />
        </div>

        <div className="rounded bg-slate-50 p-2.5 text-[11px] font-mono text-slate-600 space-y-1">
          <p className="truncate">Saved chunk: {checkpoint.lastChunkIndex}</p>
          <p className="truncate">Byte offset: {checkpoint.lastOffset}</p>
          <p className="truncate">SHA-256: {checkpoint.expectedSha256 || "Pending verification"}</p>
        </div>

        {error && <p className="text-xs text-rose-600">{error}</p>}

        <div className="pt-1 flex justify-end">
          <Button
            size="sm"
            className="bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold"
            disabled={isResuming}
            onClick={() => onResume(checkpoint.transferId)}
          >
            <Play className="mr-1.5 h-3.5 w-3.5" />
            {isResuming ? "Resuming..." : "Resume Transfer"}
          </Button>
        </div>
      </CardContent>
    </Card>
  );
}
