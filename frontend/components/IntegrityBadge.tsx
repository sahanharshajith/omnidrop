"use client";

import { Badge } from "@/components/ui/badge";
import { ShieldCheck, ShieldAlert } from "lucide-react";

interface IntegrityBadgeProps {
  /** Expected SHA-256 from the file offer. Empty means the hash is not known yet. */
  sha256?: string | null;
  /** Set after a completed check. Omitted while the transfer is still partial. */
  verified?: boolean;
  className?: string;
}

/**
 * MEMBER 5: shows whether a transfer still owes an SHA-256 check, passed it, or failed it.
 */
export function IntegrityBadge({ sha256, verified, className }: IntegrityBadgeProps) {
  if (verified === true) {
    return (
      <Badge variant="success" className={className} data-integrity="verified">
        <ShieldCheck className="mr-1 h-3 w-3" aria-hidden="true" />
        SHA-256 verified
      </Badge>
    );
  }
  if (verified === false) {
    return (
      <Badge variant="destructive" className={className} data-integrity="failed">
        <ShieldAlert className="mr-1 h-3 w-3" aria-hidden="true" />
        SHA-256 failed
      </Badge>
    );
  }
  if (sha256) {
    return (
      <Badge variant="warning" className={className} data-integrity="pending">
        <ShieldCheck className="mr-1 h-3 w-3" aria-hidden="true" />
        SHA-256 pending
      </Badge>
    );
  }
  return (
    <Badge variant="secondary" className={className} data-integrity="unknown">
      Hash unknown
    </Badge>
  );
}
