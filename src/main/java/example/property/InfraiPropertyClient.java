package example.property;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class InfraiPropertyClient {
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json;
    private final String baseUrl;
    private final String key;

    public InfraiPropertyClient(ObjectMapper json, @Value("${infrai.base-url}") String baseUrl) {
        this.json = json;
        this.baseUrl = baseUrl;
        this.key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("Set INFRAI_API_KEY");
    }

    public JsonNode addDomain(String domain) {
        return call("POST", "/v1/dns/domain/add", Map.of("domain", domain));
    }

    public JsonNode verifyDomain(String domain) {
        return call("POST", "/v1/dns/domain/verify", Map.of("domain", domain));
    }

    public JsonNode createTxt(String zoneId, String name, String content) {
        String recordId = UUID.nameUUIDFromBytes((zoneId + ":" + name + ":" + content).getBytes(StandardCharsets.UTF_8)).toString();
        return call("POST", "/v1/dns/record/create", Map.of("zone_id", zoneId, "record_type", "TXT",
                "name", name, "content", content, "record_id", recordId));
    }

    public JsonNode createUser(String email, String name, Map<String, Object> workspace) {
        return call("POST", "/v1/auth/user/create", Map.of("email", email, "name", name == null ? "" : name,
                "metadata", Map.of("workspace", workspace),
                "idempotency_key", UUID.nameUUIDFromBytes((email + ":" + workspace.get("domain")).getBytes(StandardCharsets.UTF_8)).toString()));
    }

    private JsonNode call(String method, String path, Map<String, ?> fields) {
        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .timeout(Duration.ofSeconds(20))
                        .header("Authorization", "Bearer " + key)
                        .header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(fields)))
                        .build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                JsonNode envelope = json.readTree(response.body());
                if (response.statusCode() == 429 && attempt < 3) {
                    long backoff = 1L << attempt;
                    String retryAfter = response.headers().firstValue("Retry-After").orElse("");
                    try { backoff = Math.max(backoff, Long.parseLong(retryAfter)); }
                    catch (NumberFormatException ignored) { }
                    Thread.sleep(Math.min(backoff, 30) * 1000);
                    continue;
                }
                if (!envelope.path("ok").asBoolean(false)) {
                    JsonNode error = envelope.path("error");
                    throw new InfraiException(error.path("code").asText("REQUEST_REJECTED"),
                            error.path("message").asText("Request rejected"), response.statusCode());
                }
                if (response.statusCode() >= 500) throw new IOException("Upstream response could not be completed");
                return envelope.path("data");
            } catch (IOException e) {
                throw new InfraiException("TRANSPORT_ERROR", e.getMessage(), 502);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InfraiException("INTERRUPTED", "Request interrupted", 503);
            }
        }
        throw new InfraiException("RATE_LIMITED", "Retry later", 429);
    }

    public static class InfraiException extends RuntimeException {
        private final String code;
        private final int status;
        public InfraiException(String code, String message, int status) {
            super(message);
            this.code = code;
            this.status = status;
        }
        public String code() { return code; }
        public int status() { return status; }
    }
}
