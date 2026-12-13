package com.depottextile.caisse.api;

import com.depottextile.caisse.i18n.Texts;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

public class HttpDepotApi implements DepotApi {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final int OK = 200;

    private final URI server;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(PATIENCE).build();
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());

    public HttpDepotApi(URI server) {
        this.server = server;
    }

    @Override
    public Session logInWithPin(String username, String pin) {
        HttpResponse<String> answer = post("/api/auth/pin-login", Map.of("username", username, "pin", pin));
        if (answer.statusCode() != OK) {
            throw new ApiException(refusalOf(answer.body()));
        }
        try {
            return json.readValue(answer.body(), Session.class);
        } catch (JsonProcessingException unreadable) {
            throw new ApiException(Texts.get("error.server.unexpected"));
        }
    }

    private HttpResponse<String> post(String path, Map<String, String> body) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(server + path))
                    .timeout(PATIENCE)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException unreachable) {
            throw new ApiException(Texts.get("error.server.unreachable"));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ApiException(Texts.get("error.server.unreachable"));
        }
    }

    /** The server answers a refusal with a French sentence in "detail": it is shown as it is. */
    private String refusalOf(String body) {
        try {
            JsonNode detail = json.readTree(body).path("detail");
            return detail.isTextual() ? detail.asText() : Texts.get("error.server.unexpected");
        } catch (JsonProcessingException notAProblem) {
            return Texts.get("error.server.unexpected");
        }
    }
}
