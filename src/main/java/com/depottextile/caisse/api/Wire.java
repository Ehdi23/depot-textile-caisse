package com.depottextile.caisse.api;

import com.depottextile.caisse.i18n.Texts;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.function.Consumer;

public class Wire {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final int SUCCESS = 200;
    private static final int REDIRECTION = 300;

    private final URI server;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(PATIENCE).build();
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());
    private volatile Consumer<Boolean> reachability = reachable -> { };

    public Wire(URI server) {
        this.server = server;
    }

    public void whenReachabilityIsKnown(Consumer<Boolean> listener) {
        reachability = listener;
    }

    static String asPathSegment(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    String get(Session session, String path) {
        return send(as(session, HttpRequest.newBuilder(URI.create(server + path)).timeout(PATIENCE).GET()));
    }

    String postOpenly(String path, Map<String, ?> content) {
        return send(request(path).POST(body(content)));
    }

    String post(Session session, String path, Map<String, ?> content) {
        return send(as(session, request(path).POST(body(content))));
    }

    String put(Session session, String path, Map<String, ?> content) {
        return send(as(session, request(path).PUT(body(content))));
    }

    String delete(Session session, String path) {
        return send(as(session, request(path).DELETE()));
    }

    <T> T read(String body, Class<T> type) {
        try {
            return json.readValue(body, type);
        } catch (JsonProcessingException unreadable) {
            throw new ApiException(Texts.get("error.server.unexpected"));
        }
    }

    JsonNode contentOf(String page) {
        try {
            return json.readTree(page).path("content");
        } catch (JsonProcessingException unreadable) {
            throw new ApiException(Texts.get("error.server.unexpected"));
        }
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(server + path)).timeout(PATIENCE)
                .header("Content-Type", "application/json");
    }

    private HttpRequest.BodyPublisher body(Map<String, ?> content) {
        try {
            return HttpRequest.BodyPublishers.ofString(json.writeValueAsString(content), StandardCharsets.UTF_8);
        } catch (JsonProcessingException unwritable) {
            throw new IllegalStateException(unwritable);
        }
    }

    private static HttpRequest.Builder as(Session session, HttpRequest.Builder request) {
        return request.header("Authorization", "Bearer " + session.accessToken());
    }

    private String send(HttpRequest.Builder request) {
        try {
            HttpResponse<String> answer = http.send(request.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            reachability.accept(true);
            if (answer.statusCode() < SUCCESS || answer.statusCode() >= REDIRECTION) {
                throw new ApiException(answer.statusCode(), refusalOf(answer.body()));
            }
            return answer.body();
        } catch (IOException unreachable) {
            reachability.accept(false);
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
