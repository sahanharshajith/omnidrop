import type { NextConfig } from "next";
import { PHASE_DEVELOPMENT_SERVER } from "next/constants";

export default function nextConfig(phase: string): NextConfig {
  const isDev = phase === PHASE_DEVELOPMENT_SERVER;

  return {
    // Isolate dev cache from production builds so `next build` / `package-windows.ps1`
    // never deletes or corrupts files while `next dev` is running.
    distDir: isDev ? ".next-dev" : ".next",
    ...(isDev ? {} : { output: "export" }),
    reactStrictMode: true,
    // Support offline multi-device access without CORS blocking on image/fonts
    images: {
      unoptimized: true,
    },
  };
}
