import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;

/**
 * HMAC-SHA256 request signer — standalone, JDK-only reference implementation.
 * Algorithm is identical to the server side (UnifiedAuthFilter).
 *
 * Build & run (JDK 17+):
 *   javac -encoding UTF-8 HmacSignatureExample.java
 *   java HmacSignatureExample                              # print known-answer vectors
 *   java HmacSignatureExample <secret> <timestamp> <nonce> <body>   # sign your own values
 *
 * Sign text = timestamp + "\n" + nonce + "\n" + rawBody
 *   - GET/DELETE/no-body requests: rawBody = "" (empty string)
 *   - GET with query string: query is NOT part of the signature; rawBody is still ""
 *   - multipart upload: rawBody = "" (file bytes are NOT signed)
 *   - timestamp is trimmed before signing; nonce is used as-is
 * Send header X-Signature = Base64 value (Hex also accepted by the server).
 */
public final class HmacSignatureExample {

    private HmacSignatureExample() {
    }

    public static void main(String[] args) {
        if (args.length >= 4) {
            String secret = args[0];
            String timestamp = args[1];
            String nonce = args[2];
            String body = String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length));
            sign("custom", secret, timestamp, nonce, body);
            return;
        }

        System.out.println("=== KNOWN-ANSWER VECTORS (do not edit) ===");
        sign("vector-1 / GET, empty body", "test-secret-1234567890", "1700000000", "nonce-123456", "");
        sign("vector-2 / POST, JSON body", "test-secret-1234567890", "1700000000", "nonce-abcdef",
                "{\"deviceId\":\"BOX001\",\"reportType\":\"alarm\"}");
        sign("vector-3 / POST, unicode body", "vue-test-secret-0987654321", "1700000001", "vue-nonce-001",
                "{\"name\":\"测试\",\"v\":1}");
    }

    private static void sign(String label, String secret, String timestamp, String nonce, String body) {
        String signText = timestamp.trim() + "\n" + nonce + "\n" + body;
        byte[] mac = hmacSha256(secret, signText);
        System.out.println("[" + label + "]");
        System.out.println("  secret    = " + secret);
        System.out.println("  timestamp = " + timestamp);
        System.out.println("  nonce     = " + nonce);
        System.out.println("  body      = " + body);
        System.out.println("  signText  = " + signText.replace("\n", "\\n"));
        System.out.println("  Base64    = " + Base64.getEncoder().encodeToString(mac));
        System.out.println("  Hex       = " + HexFormat.of().formatHex(mac));
        System.out.println();
    }

    /** 与服务端 UnifiedAuthFilter.hmac(...) 完全一致。 */
    public static byte[] hmacSha256(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 计算失败", e);
        }
    }
}
