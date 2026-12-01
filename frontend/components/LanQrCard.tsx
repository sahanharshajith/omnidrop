"use client";

import { useEffect, useMemo, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Check, Copy, QrCode, Smartphone } from "lucide-react";

interface LanQrCardProps {
  ipAddresses: string[];
  httpPort?: number;
}

export function LanQrCard({ ipAddresses, httpPort = 8080 }: LanQrCardProps) {
  const availableIps = useMemo(
    () => (ipAddresses.length > 0 ? ipAddresses : ["127.0.0.1"]),
    [ipAddresses]
  );

  const [selectedIp, setSelectedIp] = useState<string>(availableIps[0]);
  const [activePort, setActivePort] = useState<string>(String(httpPort));
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    if (!availableIps.includes(selectedIp)) {
      setSelectedIp(availableIps[0]);
    }
  }, [availableIps, selectedIp]);

  useEffect(() => {
    if (typeof window !== "undefined" && window.location.port) {
      setActivePort(window.location.port);
    } else {
      setActivePort(String(httpPort));
    }
  }, [httpPort]);

  const shareUrl = `http://${selectedIp}:${activePort}`;

  const handleCopy = async () => {
    try {
      await navigator.clipboard?.writeText(shareUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // Clipboard may be unavailable in non-HTTPS contexts on older browsers
    }
  };

  return (
    <Card className="border-indigo-200/80 bg-gradient-to-br from-white to-indigo-50/40 shadow-sm">
      <CardHeader className="pb-3">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center space-x-2">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-indigo-100 text-indigo-700">
              <QrCode className="h-5 w-5" />
            </div>
            <div>
              <CardTitle className="text-base">Mobile &amp; Tablet LAN Access</CardTitle>
              <CardDescription className="text-xs">
                Scan to open OmniDrop on any device connected to the same Wi-Fi or hotspot
              </CardDescription>
            </div>
          </div>
        </div>
      </CardHeader>
      <CardContent>
        <div className="flex flex-col sm:flex-row items-center gap-5">
          <div
            className="rounded-xl border border-slate-200 bg-white p-3 shadow-xs shrink-0"
            aria-label={`QR code for ${shareUrl}`}
          >
            <QRCodeSVG value={shareUrl} size={132} level="M" />
          </div>

          <div className="flex-1 w-full space-y-3">
            {availableIps.length > 1 && (
              <div className="space-y-1">
                <label
                  htmlFor="lan-ip-select"
                  className="text-xs font-semibold text-slate-700"
                >
                  Network Adapter IP
                </label>
                <select
                  id="lan-ip-select"
                  value={selectedIp}
                  onChange={(e) => setSelectedIp(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-mono text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                >
                  {availableIps.map((ip) => (
                    <option key={ip} value={ip}>
                      {ip}
                    </option>
                  ))}
                </select>
              </div>
            )}

            <div className="flex items-center gap-2">
              <code className="flex-1 truncate rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-mono text-indigo-700">
                {shareUrl}
              </code>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={handleCopy}
                className="shrink-0 text-xs"
              >
                {copied ? (
                  <>
                    <Check className="mr-1.5 h-3.5 w-3.5 text-emerald-600" />
                    Copied
                  </>
                ) : (
                  <>
                    <Copy className="mr-1.5 h-3.5 w-3.5" />
                    Copy URL
                  </>
                )}
              </Button>
            </div>

            <div className="flex items-start space-x-2 text-xs text-slate-500">
              <Smartphone className="h-4 w-4 text-indigo-500 shrink-0 mt-0.5" />
              <span>
                No internet required. Ensure port <span className="font-mono font-semibold">{activePort}</span> is allowed in your firewall.
              </span>
            </div>
          </div>
        </div>
      </CardContent>
    </Card>
  );
}
