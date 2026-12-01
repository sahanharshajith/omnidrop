"use client";

import { useEffect, useState } from "react";
import { NodeSettings } from "@/types";
import { api } from "@/services/api";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { AlertCircle, CheckCircle2, FolderOpen, Save, Settings as SettingsIcon } from "lucide-react";

const CHUNK_OPTIONS = [
  { label: "16 KB (Low memory)", value: 16384 },
  { label: "32 KB", value: 32768 },
  { label: "64 KB (Default)", value: 65536 },
  { label: "128 KB (Fast LAN)", value: 131072 },
  { label: "256 KB (High throughput)", value: 262144 },
];

export default function SettingsPage() {
  const [settings, setSettings] = useState<NodeSettings | null>(null);
  const [nodeName, setNodeName] = useState("");
  const [downloadsDir, setDownloadsDir] = useState("");
  const [chunkSizeBytes, setChunkSizeBytes] = useState(65536);
  const [requireConsent, setRequireConsent] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadSettings = async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await api.getSettings();
      setSettings(data);
      setNodeName(data.nodeName);
      setDownloadsDir(data.downloadsDir);
      setChunkSizeBytes(data.chunkSizeBytes);
      setRequireConsent(Boolean(data.requireConsent));
    } catch (e: unknown) {
      setErrorMessage(e instanceof Error ? e.message : "Failed to load settings");
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    loadSettings();
  }, []);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSaving(true);
    setStatusMessage(null);
    setErrorMessage(null);
    try {
      const updated = await api.updateSettings({
        nodeName,
        downloadsDir,
        chunkSizeBytes,
        requireConsent,
      });
      setSettings(updated);
      setStatusMessage("Node settings updated and broadcast to nearby peers.");
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : "Failed to save settings");
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <div className="space-y-6 max-w-3xl mx-auto">
      <div className="flex items-center justify-between gap-4">
        <div>
          <div className="flex items-center space-x-2">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Node Settings</h1>
            <Badge variant="secondary" className="text-xs">Runtime Config</Badge>
          </div>
          <p className="text-xs sm:text-sm text-slate-500">
            Customize your device name, downloads folder, and TCP chunk size without restarting.
          </p>
        </div>
      </div>

      <Card>
        <CardHeader>
          <div className="flex items-center space-x-2">
            <SettingsIcon className="h-5 w-5 text-indigo-600" />
            <div>
              <CardTitle className="text-base">General &amp; Transfer Preferences</CardTitle>
              <CardDescription className="text-xs">
                Changes take effect immediately for new discovery beacons and file transfers.
              </CardDescription>
            </div>
          </div>
        </CardHeader>
        <CardContent>
          {isLoading ? (
            <p className="text-xs text-slate-500 py-4">Loading current node settings...</p>
          ) : (
            <form onSubmit={handleSave} className="space-y-4">
              <div className="space-y-1.5">
                <label htmlFor="node-name-input" className="text-xs font-semibold text-slate-700">
                  Device Display Name
                </label>
                <input
                  id="node-name-input"
                  type="text"
                  value={nodeName}
                  onChange={(e) => setNodeName(e.target.value)}
                  maxLength={64}
                  required
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                />
              </div>

              <div className="space-y-1.5">
                <label htmlFor="downloads-dir-input" className="text-xs font-semibold text-slate-700">
                  Downloads Directory
                </label>
                <div className="flex items-center space-x-2">
                  <FolderOpen className="h-4 w-4 text-slate-400 shrink-0" />
                  <input
                    id="downloads-dir-input"
                    type="text"
                    value={downloadsDir}
                    onChange={(e) => setDownloadsDir(e.target.value)}
                    required
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-mono text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div className="space-y-1.5">
                <label htmlFor="chunk-size-select" className="text-xs font-semibold text-slate-700">
                  TCP Streaming Chunk Size
                </label>
                <select
                  id="chunk-size-select"
                  value={chunkSizeBytes}
                  onChange={(e) => setChunkSizeBytes(Number(e.target.value))}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                >
                  {CHUNK_OPTIONS.map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {opt.label}
                    </option>
                  ))}
                </select>
              </div>

              <label className="flex items-start space-x-3 rounded-lg border border-slate-200 bg-slate-50 p-3 cursor-pointer">
                <input
                  type="checkbox"
                  checked={requireConsent}
                  onChange={(e) => setRequireConsent(e.target.checked)}
                  className="mt-0.5 h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
                <div className="text-xs">
                  <span className="font-semibold text-slate-800 block">
                    Require Approval for Incoming Files
                  </span>
                  <span className="text-slate-500">
                    When enabled, incoming transfers pause for Accept / Decline confirmation before downloading.
                  </span>
                </div>
              </label>

              {settings && (
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs text-slate-600 grid grid-cols-1 sm:grid-cols-3 gap-2 font-mono">
                  <div className="truncate">Node ID: {settings.nodeId}</div>
                  <div>TCP Port: {settings.tcpPort}</div>
                  <div>UDP Port: {settings.udpPort}</div>
                </div>
              )}

              {errorMessage && (
                <div className="flex items-center space-x-2 rounded-lg bg-rose-50 p-3 text-xs text-rose-700">
                  <AlertCircle className="h-4 w-4 shrink-0 text-rose-500" />
                  <span>{errorMessage}</span>
                </div>
              )}

              {statusMessage && (
                <div className="flex items-center space-x-2 rounded-lg bg-emerald-50 p-3 text-xs text-emerald-700">
                  <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-500" />
                  <span>{statusMessage}</span>
                </div>
              )}

              <div className="flex justify-end">
                <Button type="submit" disabled={isSaving} className="font-semibold text-xs">
                  <Save className="mr-2 h-4 w-4" />
                  {isSaving ? "Saving..." : "Save Settings"}
                </Button>
              </div>
            </form>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
