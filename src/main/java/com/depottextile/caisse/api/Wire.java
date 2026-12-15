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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

public class Wire {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final int SUCCESS = 200;
    private static final int REDIRECTION = 300;
    private static final int UNREADABLE_FILE = 400;
    private static final Duration UPLOAD_PATIENCE = Duration.ofMinutes(3);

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

    String upload(Session session, String path, Path file) {
        String boundary = "depot-" + UUID.randomUUID();
        try {
            byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"invoice\""
                    + "\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8);
            byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(server + path)).timeout(UPLOAD_PATIENCE)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(head, Files.readAllBytes(file), tail)));
            return send(as(session, request));
        } catch (IOException unreadable) {
            throw new ApiException(UNREADABLE_FILE, Texts.get("error.file.unreadable"));
        }
    }

    byte[] bytes(Session session, String path) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(server + path)).timeout(PATIENCE).GET();
        return answer(as(session, request), HttpResponse.BodyHandlers.ofByteArray(),
                refused -> new String(refused, StandardCharsets.UTF_8));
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
        return answer(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), refused -> refused);
    }

    private <T> T answer(HttpRequest.Builder request, HttpResponse.BodyHandler<T> reader, Function<T, String> text) {
        try {
            HttpResponse<T> answer = http.send(request.build(), reader);
            reachability.accept(true);
            if (answer.statusCode() < SUCCESS || answer.statusCode() >= REDIRECTION) {
                throw new ApiException(answer.statusCode(), refusalOf(text.apply(answer.body())));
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
