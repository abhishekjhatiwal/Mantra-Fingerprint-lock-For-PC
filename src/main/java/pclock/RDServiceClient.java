package pclock;

import javax.net.ssl.*;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

/**
 * Talks to the Mantra RD Service running locally on the machine.
 * RD Service listens on 127.0.0.1, discoverable on ports 11100-11120,
 * and uses a self-signed HTTPS certificate (that's why we need the
 * relaxed TrustManager below -- ONLY trust it for localhost calls,
 * never reuse this TrustManager for anything that talks to the internet).
 */
public class RDServiceClient {

    private static final int[] CANDIDATE_PORTS;
    static {
        CANDIDATE_PORTS = new int[21];
        for (int i = 0; i <= 20; i++) CANDIDATE_PORTS[i] = 11100 + i;
    }

    private int discoveredPort = -1;

    /**
     * The standard UIDAI-style PidOptions capture request.
     * fCount=1 -> capture a single finger. timeout in ms.
     * NOTE: Some Mantra RD Service versions expect extra fields inside
     * <CustOpts> (e.g. a "mantrakeyvalue" param). If capture calls fail
     * with a malformed-request error, open the sample capture request
     * that ships with the RD Service installer (usually alongside the
     * RDService Test App) and diff it against this template.
     */
    private static String captureRequestXml(int timeoutMs) {
        return "<PidOptions ver=\"1.0\">"
                + "<Opts fCount=\"1\" fType=\"0\" iCount=\"0\" iType=\"0\" pCount=\"0\" pType=\"0\" "
                + "format=\"0\" pidVer=\"2.0\" timeout=\"" + timeoutMs + "\" posh=\"UNKNOWN\" env=\"P\" wadh=\"\"/>"
                + "<CustOpts><Param name=\"mantrakeyvalue\" value=\"\"/></CustOpts>"
                + "</PidOptions>";
    }

    /** Finds which port in the 11100-11120 range the local RD Service is listening on. */
    public int discoverPort() throws Exception {
        if (discoveredPort > 0) return discoveredPort;
        SSLContext ctx = trustAllLocalhostContext();
        for (int port : CANDIDATE_PORTS) {
            try {
                URL url = new URL("https://127.0.0.1:" + port + "/rd/info");
                HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
                conn.setSSLSocketFactory(ctx.getSocketFactory());
                conn.setHostnameVerifier((h, s) -> true);
                conn.setConnectTimeout(300);
                conn.setReadTimeout(300);
                conn.setRequestMethod("RDSERVICE"); // RDService's /rd/info uses a custom verb
                int code = conn.getResponseCode();
                if (code > 0) {
                    discoveredPort = port;
                    return port;
                }
            } catch (Exception ignored) {
                // try next port
            }
        }
        throw new IllegalStateException("Mantra RD Service not found on any port 11100-11120. "
                + "Confirm the RD Service is running in Services (services.msc) and the device is plugged in.");
    }

    /**
     * Triggers a fingerprint capture and returns the raw PID response XML
     * (base64 biometric block signed by the device). This is what you pass
     * to your matching module (see FingerprintMatcher).
     */
    public String capture(int timeoutMs) throws Exception {
        int port = discoverPort();
        SSLContext ctx = trustAllLocalhostContext();

        URL url = new URL("https://127.0.0.1:" + port + "/rd/capture");
        HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
        conn.setSSLSocketFactory(ctx.getSocketFactory());
        conn.setHostnameVerifier((h, s) -> true);
        conn.setRequestMethod("CAPTURE"); // RD Service uses non-standard HTTP verbs
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "text/xml");
        conn.setConnectTimeout(2000);
        conn.setReadTimeout(timeoutMs + 3000);

        byte[] body = captureRequestXml(timeoutMs).getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body);
        }

        int status = conn.getResponseCode();
        java.io.InputStream is = (status >= 200 && status < 300) ? conn.getInputStream() : conn.getErrorStream();
        String response = new String(is.readAllBytes(), StandardCharsets.UTF_8);

        if (status < 200 || status >= 300) {
            throw new RuntimeException("Capture failed (HTTP " + status + "): " + response);
        }
        return response; // raw PID XML - hand this to FingerprintMatcher
    }

    /** Trust manager scoped ONLY to localhost RD Service self-signed certs. */
    private static SSLContext trustAllLocalhostContext() throws Exception {
        TrustManager[] trustAll = new TrustManager[]{
                new X509TrustManager() {
                    public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                    public void checkClientTrusted(X509Certificate[] c, String a) {}
                    public void checkServerTrusted(X509Certificate[] c, String a) {}
                }
        };
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, trustAll, new SecureRandom());
        return ctx;
    }
}
