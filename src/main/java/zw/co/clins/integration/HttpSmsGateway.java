package zw.co.clins.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * A generic HTTP gateway that fits most SMS and WhatsApp providers without a
 * vendor SDK. The request is described entirely by configuration:
 *
 * <pre>
 * app.sms.enabled: true
 * app.sms.url: https://provider.example/v1/messages
 * app.sms.body: to={to}&amp;text={message}&amp;from={sender}
 * app.sms.auth-header: Bearer abc123
 * </pre>
 *
 * <p>{@code {to}}, {@code {message}} and {@code {sender}} are substituted and URL
 * encoded. Providers wanting JSON simply get a JSON body template instead.
 */
@Component
@Order(100)
@ConditionalOnProperty(prefix = "app.sms", name = "enabled", havingValue = "true")
public class HttpSmsGateway implements SmsGateway {

    private static final Logger log = LoggerFactory.getLogger(HttpSmsGateway.class);

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final String url;
    private final String bodyTemplate;
    private final String contentType;
    private final String authHeader;
    private final String sender;

    public HttpSmsGateway(@Value("${app.sms.url:}") String url,
                          @Value("${app.sms.body:to={to}&message={message}}") String bodyTemplate,
                          @Value("${app.sms.content-type:application/x-www-form-urlencoded}") String contentType,
                          @Value("${app.sms.auth-header:}") String authHeader,
                          @Value("${app.sms.sender:}") String sender) {
        this.url = url;
        this.bodyTemplate = bodyTemplate;
        this.contentType = contentType;
        this.authHeader = authHeader;
        this.sender = sender;
    }

    @Override
    public String name() {
        return "http";
    }

    @Override
    public void send(String toPhoneNumber, String message) {
        if (url == null || url.isBlank()) {
            throw new SmsDeliveryException("app.sms.enabled is true but app.sms.url is not set");
        }

        Map<String, String> values = new HashMap<>();
        values.put("to", toPhoneNumber);
        values.put("message", message);
        values.put("sender", sender);

        String body = bodyTemplate;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            body = body.replace("{" + entry.getKey() + "}", encode(entry.getValue()));
        }

        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", contentType)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));

            if (authHeader != null && !authHeader.isBlank()) {
                request.header("Authorization", authHeader);
            }

            HttpResponse<String> response = http.send(request.build(),
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 300) {
                throw new SmsDeliveryException("Provider returned " + response.statusCode()
                        + ": " + response.body());
            }
            log.debug("Sent SMS to {}", toPhoneNumber);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SmsDeliveryException("Interrupted while sending SMS", e);
        } catch (SmsDeliveryException e) {
            throw e;
        } catch (Exception e) {
            throw new SmsDeliveryException("Could not reach the SMS provider: " + e.getMessage(), e);
        }
    }

    /**
     * Form bodies need percent encoding; JSON bodies need their quotes escaped.
     * Which one applies is decided by the configured content type.
     */
    private String encode(String value) {
        String raw = value != null ? value : "";
        if (contentType.contains("json")) {
            return raw.replace("\\", "\\\\").replace("\"", "\\\"")
                    .replace("\n", "\\n").replace("\r", "");
        }
        return java.net.URLEncoder.encode(raw, StandardCharsets.UTF_8);
    }
}
