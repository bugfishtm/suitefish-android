package com.suitefish.suitefishapk.net;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;

public class LocalNetworkTest {

    @Test
    public void onlyLocalServersNeedThePermission() throws UnknownHostException {
        for (String local : new String[]{"192.168.1.10", "10.0.0.5", "172.16.0.1", "172.31.255.254", "169.254.1.1",
                "100.64.0.1", "100.127.255.254", "fe80::1", "fd12:3456::1"}) {
            assertTrue(local, LocalNetwork.isLocal(InetAddress.getByName(local)));
        }
        for (String online : new String[]{"203.0.113.10", "172.32.0.1", "100.63.255.255", "100.128.0.1", "192.169.0.1",
                "2001:db8::1"}) {
            assertFalse(online, LocalNetwork.isLocal(InetAddress.getByName(online)));
        }
    }
}
