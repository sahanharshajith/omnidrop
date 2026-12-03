package com.omnidrop.utils;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

/**
 * Enumerates active local network interfaces to identify IPv4 addresses and broadcast targets.
 * Prioritizes real physical LAN/Wi-Fi adapters ahead of virtual adapters (WSL, Hyper-V, VirtualBox, Docker, VPNs).
 */
public final class NetworkInterfaceUtils {

    private static final List<String> VIRTUAL_KEYWORDS = List.of(
            "virtual", "virtualbox", "vbox", "vmware", "hyper-v", "vethernet",
            "wsl", "docker", "veth", "br-", "tailscale", "zerotier", "hamachi",
            "wireguard", "tun", "tap", "utun", "npcap", "loopback", "teredo", "isatap"
    );

    private static final List<String> WIFI_KEYWORDS = List.of(
            "wi-fi", "wifi", "wlan", "wireless", "802.11"
    );

    private static final List<String> ETHERNET_KEYWORDS = List.of(
            "ethernet", "eth", "enp", "eno", "ens", "lan"
    );

    private NetworkInterfaceUtils() {}

    public static List<InetAddress> getLocalIPv4Addresses() {
        List<ScoredAddress> scored = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) return List.of();

            for (NetworkInterface nif : Collections.list(interfaces)) {
                if (nif.isLoopback() || !nif.isUp()) continue;

                boolean virtualOrPtp = nif.isVirtual() || nif.isPointToPoint();
                String name = nif.getName() != null ? nif.getName() : "";
                String displayName = nif.getDisplayName() != null ? nif.getDisplayName() : "";

                for (InterfaceAddress ifAddr : nif.getInterfaceAddresses()) {
                    InetAddress addr = ifAddr.getAddress();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                        int score = scoreInterface(name, displayName, addr, virtualOrPtp);
                        scored.add(new ScoredAddress(addr, score));
                    }
                }
            }
        } catch (SocketException ignored) {}

        scored.sort(Comparator.comparingInt(ScoredAddress::score).reversed());

        List<InetAddress> addresses = new ArrayList<>();
        for (ScoredAddress entry : scored) {
            if (!addresses.contains(entry.address())) {
                addresses.add(entry.address());
            }
        }

        if (addresses.isEmpty()) {
            try {
                addresses.add(InetAddress.getLocalHost());
            } catch (Exception ignored) {}
        }
        return addresses;
    }

    static int scoreInterface(String name, String displayName, InetAddress addr, boolean virtualOrPtp) {
        String combined = ((name == null ? "" : name) + " " + (displayName == null ? "" : displayName))
                .toLowerCase(Locale.ROOT);

        int score = 0;
        boolean isVirtual = virtualOrPtp || containsAny(combined, VIRTUAL_KEYWORDS);

        if (isVirtual) {
            score -= 100;
        } else if (containsAny(combined, WIFI_KEYWORDS)) {
            score += 50;
        } else if (containsAny(combined, ETHERNET_KEYWORDS)) {
            score += 35;
        } else {
            score += 10;
        }

        if (addr != null) {
            String ip = addr.getHostAddress();
            if (addr.isLinkLocalAddress()) {
                score -= 200;
            } else if (ip.startsWith("192.168.")) {
                score += 20;
            } else if (addr.isSiteLocalAddress()) {
                score += 10;
            }
        }
        return score;
    }

    private static boolean containsAny(String text, List<String> keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private record ScoredAddress(InetAddress address, int score) {}

    public static List<InetAddress> getBroadcastAddresses() {
        List<InetAddress> broadcastList = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) return broadcastList;

            for (NetworkInterface nif : Collections.list(interfaces)) {
                if (nif.isLoopback() || !nif.isUp()) continue;
                // Skip WSL/Hyper-V/VPN adapters: no other LAN device is there, and a copy sent
                // there makes local peers flip between the virtual IP and the real Wi-Fi IP.
                if (scoreInterface(nif.getName(), nif.getDisplayName(), null,
                        nif.isVirtual() || nif.isPointToPoint()) < 0) continue;

                for (InterfaceAddress ifAddr : nif.getInterfaceAddresses()) {
                    InetAddress broadcast = ifAddr.getBroadcast();
                    if (broadcast != null && broadcast instanceof Inet4Address) {
                        broadcastList.add(broadcast);
                    }
                }
            }
        } catch (SocketException ignored) {}

        if (broadcastList.isEmpty()) {
            try {
                broadcastList.add(InetAddress.getByName("255.255.255.255"));
            } catch (Exception ignored) {}
        }
        return broadcastList;
    }
}
