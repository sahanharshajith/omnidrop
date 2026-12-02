package com.omnidrop.utils;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NetworkInterfaceUtilsTest {

    @Test
    void prioritizesPhysicalWifiAndEthernetOverVirtualAdapters() throws Exception {
        InetAddress wifiIp = InetAddress.getByName("192.168.217.201");
        InetAddress ethIp = InetAddress.getByName("192.168.1.50");
        InetAddress vboxIp = InetAddress.getByName("192.168.56.1");
        InetAddress wslIp = InetAddress.getByName("172.17.224.1");
        InetAddress dockerIp = InetAddress.getByName("172.17.0.1");

        int wifiScore = NetworkInterfaceUtils.scoreInterface("wlan0", "Intel(R) Wi-Fi 6 AX201 160MHz", wifiIp, false);
        int ethScore = NetworkInterfaceUtils.scoreInterface("eth0", "Realtek PCIe GbE Family Controller Ethernet", ethIp, false);
        int vboxScore = NetworkInterfaceUtils.scoreInterface("eth2", "VirtualBox Host-Only Ethernet Adapter", vboxIp, false);
        int wslScore = NetworkInterfaceUtils.scoreInterface("eth3", "Hyper-V Virtual Ethernet Adapter", wslIp, false);
        int dockerScore = NetworkInterfaceUtils.scoreInterface("docker0", "docker0", dockerIp, false);

        assertTrue(wifiScore > ethScore, "Wi-Fi should rank above Ethernet for mobile LAN QR access");
        assertTrue(ethScore > vboxScore, "Physical Ethernet should rank above VirtualBox");
        assertTrue(ethScore > wslScore, "Physical Ethernet should rank above WSL/Hyper-V");
        assertTrue(ethScore > dockerScore, "Physical Ethernet should rank above Docker");
        assertTrue(vboxScore < 0, "VirtualBox should receive a negative score");
        assertTrue(wslScore < 0, "WSL/Hyper-V should receive a negative score");
    }

    @Test
    void penalizesLinkLocalAddresses() throws Exception {
        InetAddress linkLocal = InetAddress.getByName("169.254.207.245");
        InetAddress lanIp = InetAddress.getByName("10.0.0.15");

        int linkLocalScore = NetworkInterfaceUtils.scoreInterface("eth0", "Ethernet", linkLocal, false);
        int lanScore = NetworkInterfaceUtils.scoreInterface("eth0", "Ethernet", lanIp, false);

        assertTrue(lanScore > linkLocalScore);
    }

    @Test
    void returnsAtLeastOneLocalIpv4Address() {
        List<InetAddress> addresses = NetworkInterfaceUtils.getLocalIPv4Addresses();
        assertFalse(addresses.isEmpty());
    }
}
