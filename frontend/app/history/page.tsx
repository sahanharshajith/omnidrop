"use client";

import { useEffect, useMemo, useState } from "react";
import { TransferHistoryRecord } from "@/types";
import { api } from "@/services/api";
import { formatBytes } from "@/lib/utils";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ArrowDownLeft, ArrowUpRight, History, RefreshCw, Search, Trash2 } from "lucide-react";

export default function HistoryPage() {
  const [records, setRecords] = useState<TransferHistoryRecord[]>([]);
  const [query, setQuery] = useState("");
  const [roleFilter, setRoleFilter] = useState<"ALL" | "SENDER" | "RECEIVER">("ALL");
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadHistory = async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await api.getTransferHistory();
      setRecords(data);
    } catch (e: unknown) {
      setErrorMessage(e instanceof Error ? e.message : "Failed to load history");
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    loadHistory();
  }, []);

  const handleClear = async () => {
    try {
      await api.clearTransferHistory();
      setRecords([]);
    } catch (e: unknown) {
      setErrorMessage(e instanceof Error ? e.message : "Failed to clear history");
    }
  };

  const filtered = useMemo(() => {
    return records.filter((r) => {
      if (roleFilter !== "ALL" && r.role !== roleFilter) return false;
      if (query.trim()) {
        const q = query.toLowerCase();
        const matchName = r.fileName.toLowerCase().includes(q);
        const matchPeer = (r.peerName || r.peerIp || "").toLowerCase().includes(q);
        return matchName || matchPeer;
      }
      return true;
    });
  }, [records, roleFilter, query]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center space-x-2">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Transfer History</h1>
            <Badge variant="secondary" className="text-xs">{records.length} Records</Badge>
          </div>
          <p className="text-xs sm:text-sm text-slate-500">
            Audit log of completed, interrupted, and failed file transfers on this node.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={loadHistory} className="text-xs font-semibold">
            <RefreshCw className="mr-1.5 h-3.5 w-3.5" /> Refresh
          </Button>
          {records.length > 0 && (
            <Button
              variant="outline"
              size="sm"
              onClick={handleClear}
              className="text-xs font-semibold text-rose-600 border-rose-200 hover:bg-rose-50"
            >
              <Trash2 className="mr-1.5 h-3.5 w-3.5" /> Clear History
            </Button>
          )}
        </div>
      </div>

      {/* Filters */}
      <div className="flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            type="text"
            placeholder="Filter by file name or peer..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            className="w-full rounded-lg border border-slate-300 bg-white pl-9 pr-3 py-2 text-xs text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500"
          />
        </div>
        <div className="flex items-center gap-1.5">
          {(["ALL", "SENDER", "RECEIVER"] as const).map((role) => (
            <Button
              key={role}
              size="sm"
              variant={roleFilter === role ? "default" : "outline"}
              onClick={() => setRoleFilter(role)}
              className="text-xs"
            >
              {role === "ALL" ? "All" : role === "SENDER" ? "Sent" : "Received"}
            </Button>
          ))}
        </div>
      </div>

      {errorMessage && (
        <div className="rounded-lg bg-rose-50 p-3 text-xs text-rose-700">{errorMessage}</div>
      )}

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-base flex items-center space-x-2">
            <History className="h-4 w-4 text-indigo-600" />
            <span>Recent Transfers</span>
          </CardTitle>
        </CardHeader>
        <CardContent>
          {isLoading ? (
            <p className="text-xs text-slate-500 py-6 text-center">Loading transfer history...</p>
          ) : filtered.length === 0 ? (
            <p className="text-xs text-slate-500 py-8 text-center">
              No transfer records match your current filter.
            </p>
          ) : (
            <div className="divide-y divide-slate-100">
              {filtered.map((item) => {
                const isSender = item.role === "SENDER";
                const isOk = item.state === "COMPLETED";
                return (
                  <div
                    key={`${item.transferId}-${item.role}-${item.timestamp}`}
                    className="py-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2"
                  >
                    <div className="flex items-center space-x-3 min-w-0">
                      <div
                        className={`flex h-8 w-8 items-center justify-center rounded-lg shrink-0 ${
                          isSender ? "bg-indigo-50 text-indigo-600" : "bg-emerald-50 text-emerald-600"
                        }`}
                      >
                        {isSender ? (
                          <ArrowUpRight className="h-4 w-4" />
                        ) : (
                          <ArrowDownLeft className="h-4 w-4" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <p className="text-sm font-semibold text-slate-900 truncate">{item.fileName}</p>
                        <p className="text-xs text-slate-500 truncate">
                          {isSender ? "To" : "From"}: {item.peerName || item.peerIp || "Unknown"} ·{" "}
                          {formatBytes(item.bytesTransferred)} / {formatBytes(item.totalBytes)}
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-2 self-end sm:self-center">
                      <span className="text-[11px] text-slate-400">
                        {new Date(item.timestamp).toLocaleString()}
                      </span>
                      <Badge variant={isOk ? "success" : "warning"} className="text-[10px]">
                        {item.state}
                      </Badge>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
