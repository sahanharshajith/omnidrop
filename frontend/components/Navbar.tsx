"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Radio, Send, Share2, RefreshCw, LayoutDashboard, Wifi, Download, Settings, History } from "lucide-react";
import { Badge } from "@/components/ui/badge";

interface NavbarProps {
  isWsConnected: boolean;
}

export function Navbar({ isWsConnected }: NavbarProps) {
  const pathname = usePathname();

  const navLinks = [
    { href: "/", label: "Dashboard", icon: LayoutDashboard },
    { href: "/discovery", label: "Discovery", icon: Radio },
    { href: "/transfer", label: "Transfer", icon: Send },
    { href: "/received", label: "Received", icon: Download },
    { href: "/distribution", label: "1-to-Many", icon: Share2 },
    { href: "/recovery", label: "Recovery", icon: RefreshCw },
    { href: "/history", label: "History", icon: History },
    { href: "/settings", label: "Settings", icon: Settings },
  ];

  return (
    <>
      {/* Mobile Top Bar (Brand + Socket Status) */}
      <header className="sticky top-0 z-40 flex h-14 items-center justify-between border-b border-slate-200 bg-white/95 px-4 backdrop-blur md:hidden">
        <Link href="/" className="flex items-center space-x-2">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 text-white shadow-sm">
            <Share2 className="h-4 w-4" />
          </div>
          <span className="text-base font-bold tracking-tight text-slate-900">OmniDrop</span>
        </Link>
        <Badge
          variant={isWsConnected ? "success" : "destructive"}
          className="flex items-center space-x-1.5 py-1 px-2.5 whitespace-nowrap"
        >
          <Wifi className="h-3 w-3 shrink-0" />
          <span>{isWsConnected ? "Socket Live" : "Agent Offline"}</span>
        </Badge>
      </header>

      {/* Desktop Left Sidebar */}
      <aside className="hidden md:fixed md:inset-y-0 md:left-0 md:z-40 md:flex md:w-64 md:flex-col border-r border-slate-200 bg-white">
        {/* Brand Header */}
        <div className="flex h-16 items-center border-b border-slate-200 px-5">
          <Link href="/" className="flex items-center space-x-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-600 text-white shadow-sm shrink-0">
              <Share2 className="h-5 w-5" />
            </div>
            <div className="flex flex-col">
              <span className="text-lg font-bold tracking-tight text-slate-900 leading-none">OmniDrop</span>
              <span className="mt-1 text-[10px] font-semibold uppercase tracking-wider text-indigo-600">
                Offline P2P
              </span>
            </div>
          </Link>
        </div>

        {/* Vertical Navigation Links */}
        <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-4">
          {navLinks.map((link) => {
            const Icon = link.icon;
            const isActive = pathname === link.href;
            return (
              <Link
                key={link.href}
                href={link.href}
                className={`flex items-center space-x-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition-colors ${
                  isActive
                    ? "bg-indigo-50 text-indigo-700 font-semibold shadow-2xs"
                    : "text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                }`}
              >
                <Icon className={`h-4 w-4 shrink-0 ${isActive ? "text-indigo-600" : "text-slate-400"}`} />
                <span>{link.label}</span>
              </Link>
            );
          })}
        </nav>

        {/* Bottom Connection Status */}
        <div className="border-t border-slate-200 p-4">
          <Badge
            variant={isWsConnected ? "success" : "destructive"}
            className="flex w-full items-center justify-center space-x-2 py-2 px-3 whitespace-nowrap"
          >
            <Wifi className="h-3.5 w-3.5 shrink-0" />
            <span>{isWsConnected ? "Socket Live" : "Agent Offline"}</span>
          </Badge>
        </div>
      </aside>
    </>
  );
}