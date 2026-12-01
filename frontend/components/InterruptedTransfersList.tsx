"use client";

import { Checkpoint } from "@/types";
import { ResumeActionCard } from "@/components/ResumeActionCard";
import { ShieldCheck } from "lucide-react";

interface InterruptedTransfersListProps {
  checkpoints: Checkpoint[];
  onResume: (transferId: string) => void;
  resumingId?: string | null;
  errorId?: string | null;
  error?: string | null;
}

/**
 * MEMBER 5: the interrupted-transfer list on the recovery page.
 */
export function InterruptedTransfersList({
  checkpoints,
  onResume,
  resumingId,
  errorId,
  error,
}: InterruptedTransfersListProps) {
  if (checkpoints.length === 0) {
    return (
      <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
        <ShieldCheck className="mx-auto h-12 w-12 text-emerald-500" />
        <h4 className="mt-3 font-semibold text-slate-900">All Transfers Healthy</h4>
        <p className="mt-1 text-xs text-slate-500 max-w-sm mx-auto">
          No partial files or interrupted downloads are currently awaiting recovery.
        </p>
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
      {checkpoints.map((checkpoint) => (
        <ResumeActionCard
          key={checkpoint.transferId}
          checkpoint={checkpoint}
          onResume={onResume}
          isResuming={resumingId === checkpoint.transferId}
          error={errorId === checkpoint.transferId ? error : null}
        />
      ))}
    </div>
  );
}
