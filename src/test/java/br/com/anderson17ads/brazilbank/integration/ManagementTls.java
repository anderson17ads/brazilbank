package br.com.anderson17ads.brazilbank.integration;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;

/**
 * The TLS of a client of the management port. Its certificates (src/test/resources/management-tls) were created by
 * management/tls/generate-certs.sh, valid for 100 years.
 */
final class ManagementTls {
    private static final String CA_CERT = "management-tls/ca.crt";

    private ManagementTls() {
    }

    /**
     * Trusts only the authority that signed the certificate of the port, as Prometheus and the healthcheck do.
     */
    static SSLContext trustingTheAuthority() {
        try (InputStream ca = ManagementTls.class.getClassLoader().getResourceAsStream(CA_CERT)) {
            KeyStore trusted = KeyStore.getInstance(KeyStore.getDefaultType());
            trusted.load(null, null);
            trusted.setCertificateEntry("management-ca", CertificateFactory.getInstance("X.509").generateCertificate(ca));
            TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trust.init(trusted);
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(null, trust.getTrustManagers(), null);
            return tls;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read " + CA_CERT, e);
        }
    }

    /**
     * Trusts only the authorities that come with Java (like a browser), which never signed the certificate of the port.
     */
    static SSLContext trustingOnlyJava() {
        try {
            return SSLContext.getDefault();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
