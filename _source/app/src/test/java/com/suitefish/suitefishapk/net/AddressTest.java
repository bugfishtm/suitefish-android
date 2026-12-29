package com.suitefish.suitefishapk.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.net.URL;

/** Everything that decides where the app connects to. */
public class AddressTest {

    @Test
    public void customServers() {
        assertEquals("store.example.com", ServerConfig.normalizeHost(" https://Store.Example.com/some/path "));
        assertEquals("example.com:8443", ServerConfig.normalizeHost("example.com:8443"));
        assertEquals("203.0.113.10:8443", ServerConfig.normalizeHost("203.0.113.10:8443"));
        assertEquals("192.168.0.255", ServerConfig.normalizeHost("192.168.0.255"));
        for (String bad : new String[]{null, "", "http://example.com", "example", "999.1.1.1", "1.2.3", "1.2.3.4.5",
                "example.com:0", "example.com:70000", "user@example.com", "example.com?x=1", "exa mple.com", "example.com#@evil.com"}) {
            assertNull(bad, ServerConfig.normalizeHost(bad));
        }
    }

    @Test
    public void onlyHttps() {
        assertTrue(Http.isHttpsUrl("https://example.com/a.apk"));
        assertTrue(Http.isHttpsUrl("HTTPS://example.com"));
        for (String bad : new String[]{null, "", "http://example.com", "file:///data/x", "ftp://example.com", "https://",
                "https://user:pw@example.com/", "javascript:alert(1)", "//example.com", "content://x/y"}) {
            assertFalse(bad, Http.isHttpsUrl(bad));
        }
    }

    @Test
    public void redirectsStayOnHttps() throws IOException {
        URL from = new URL("https://example.com/a/b?c=d");
        assertEquals("https://example.com/a/x", Http.redirectTarget(from, "x").toString());
        assertEquals("https://cdn.example.net/f", Http.redirectTarget(from, "//cdn.example.net/f").toString());
        for (String bad : new String[]{null, "", "http://example.com/a", "file:///etc/hosts"}) {
            assertThrows(bad, IOException.class, () -> Http.redirectTarget(from, bad));
        }
    }

    @Test
    public void untrustedCertificatesAreForOneServerOnly() throws IOException {
        assertEquals(SelfSignedTls.hostKey("Example.com"), SelfSignedTls.hostKey(new URL("https://example.com/x")));
        assertEquals(SelfSignedTls.hostKey("10.0.0.5:8443"), SelfSignedTls.hostKey(new URL("https://10.0.0.5:8443/")));
        assertFalse(SelfSignedTls.hostKey("example.com").equals(SelfSignedTls.hostKey(new URL("https://example.com:8443/"))));
        assertFalse(SelfSignedTls.hostKey("example.com").equals(SelfSignedTls.hostKey(new URL("https://cdn.example.com/"))));
    }

    @Test
    public void firstCertificateIsRemembered() {
        StringBuilder saved = new StringBuilder();
        SelfSignedTls.Pin fresh = new SelfSignedTls.Pin("", saved::append);
        assertTrue(fresh.accepts("aa"));
        assertTrue(fresh.accepts("aa"));
        assertFalse(fresh.accepts("bb"));
        assertEquals("aa", saved.toString()); // saved once, never replaced
        assertFalse(new SelfSignedTls.Pin("aa", saved::append).accepts("bb"));
    }

    @Test
    public void whatServersSend() {
        assertTrue(ApiClient.isPackageName("de.bugfish.rssreaderadvanced.pro"));
        for (String bad : new String[]{null, "", "app", "com.example/..", "com..x", "com.1x", "com.x ", "../a.b"}) {
            assertFalse(bad, ApiClient.isPackageName(bad));
        }
        assertNull(ApiClient.sha256OrNull("abc"));
        assertNull(ApiClient.httpsOrNull("http://example.com/a.png"));
        assertEquals("com.a.b_.._1.0_x.apk", ApiClient.fileName("com.a.b", "../1.0 x"));
        assertTrue(ApiClient.fileName("com.a.b", "1".repeat(500)).length() < 200);
    }
}
