package com.suitefish.suitefishapk.net;

import android.annotation.SuppressLint;

import com.suitefish.suitefishapk.util.Prefs;

import java.io.IOException;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Locale;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * "Allow untrusted certificates" for people who host their own server.
 *
 * It only ever applies to the one custom server the user entered. The key of the
 * certificate that server shows at the first connection is remembered; from then on
 * a certificate is accepted if it is valid in the normal way, or if it has that same
 * key. Somebody who gets in between later is therefore refused.
 */
public final class SelfSignedTls {

    /** The server showed another certificate than the one that was remembered. */
    public static final class CertificateChangedException extends CertificateException {
        CertificateChangedException() {
            super("The certificate of this server has changed");
        }
    }

    public interface PinListener {
        void onPinned(String pin);
    }

    /** null = off: every connection gets the normal checks of Android. */
    private static volatile Policy policy;

    private SelfSignedTls() {
    }

    /** Applies the saved settings. The default server always gets the normal checks. */
    public static void configure(Prefs prefs) {
        if (prefs.isUsingCustomServer() && prefs.isAllowInsecureTls()) {
            allow(prefs.getCustomHost(), prefs.getPinnedKey(), prefs::setPinnedKey);
        } else {
            off();
        }
    }

    /**
     * @param host host[:port] of the custom server
     * @param pin  the remembered key, or empty to remember the next one
     */
    public static void allow(String host, String pin, PinListener listener) {
        try {
            // Always a new object, so that no open connection with older rules is reused.
            policy = new Policy(host, pin, listener);
        } catch (GeneralSecurityException e) {
            policy = null; // then the normal checks apply
        }
    }

    public static void off() {
        policy = null;
    }

    static void apply(HttpsURLConnection c, URL url) {
        Policy p = policy;
        if (p != null && p.host.equals(hostKey(url))) {
            c.setSSLSocketFactory(p.factory);
            c.setHostnameVerifier(p);
        }
    }

    /** True if a request failed because the server no longer shows the remembered certificate. */
    public static boolean isCertificateChanged(IOException e) {
        if (policy != null && e instanceof SSLPeerUnverifiedException) return true;
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof CertificateChangedException) return true;
        }
        return false;
    }

    static String hostKey(URL url) {
        int port = url.getPort() == -1 ? 443 : url.getPort();
        return url.getHost().toLowerCase(Locale.ROOT) + ":" + port;
    }

    static String hostKey(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        return h.indexOf(':') >= 0 ? h : h + ":443";
    }

    /** SHA-256 of the public key, so that a renewed certificate with the same key still fits. */
    static String fingerprint(Certificate cert) {
        try {
            return Http.hex(MessageDigest.getInstance("SHA-256").digest(cert.getPublicKey().getEncoded()));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // every Android version has SHA-256
        }
    }

    /** The remembered key of one server. The first key it is asked about becomes that key. */
    static final class Pin {
        private final PinListener listener;
        private String value;

        Pin(String value, PinListener listener) {
            this.value = value == null ? "" : value;
            this.listener = listener;
        }

        synchronized boolean accepts(String seen) {
            if (value.isEmpty()) {
                value = seen;
                listener.onPinned(seen);
            }
            return value.equals(seen);
        }
    }

    // The trust manager does check: the system's opinion first, then the remembered key.
    @SuppressLint("CustomX509TrustManager")
    private static final class Policy implements X509TrustManager, HostnameVerifier {
        final String host;
        final SSLSocketFactory factory;
        private final Pin pin;
        private final X509TrustManager system;

        Policy(String host, String pin, PinListener listener) throws GeneralSecurityException {
            this.host = hostKey(host);
            this.pin = new Pin(pin, listener);
            this.system = systemTrustManager();
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, new TrustManager[]{this}, null);
            this.factory = ctx.getSocketFactory();
        }

        private static X509TrustManager systemTrustManager() throws GeneralSecurityException {
            TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            f.init((KeyStore) null);
            for (TrustManager t : f.getTrustManagers()) {
                if (t instanceof X509TrustManager) return (X509TrustManager) t;
            }
            throw new GeneralSecurityException("No system trust manager");
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            if (chain == null || chain.length == 0) throw new CertificateException("No certificate");
            try {
                system.checkServerTrusted(chain, authType);
            } catch (CertificateException e) {
                if (!pin.accepts(fingerprint(chain[0]))) throw new CertificateChangedException();
            }
        }

        @Override
        public boolean verify(String hostname, SSLSession session) {
            boolean nameFits = HttpsURLConnection.getDefaultHostnameVerifier().verify(hostname, session);
            try {
                // Asked in every case: the key of a valid certificate is remembered too,
                // otherwise the first forged one would be taken for the first visit.
                boolean known = pin.accepts(fingerprint(session.getPeerCertificates()[0]));
                return nameFits || known;
            } catch (SSLException e) {
                return false;
            }
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            throw new CertificateException("Not a server");
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return system.getAcceptedIssuers();
        }
    }
}
