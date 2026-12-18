package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class AuthorHistoryService {

    private static final String BASE_URL = "https://jsonmock.hackerrank.com/api/";
    private static final String ARTICLE_USERS_ENDPOINT = "article_users?username=";
    private static final String ARTICLES_ENDPOINT = "articles?author=";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public AuthorHistoryService() {
        this(HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT).build(), new ObjectMapper());
    }

    public AuthorHistoryService(HttpClient httpClient, ObjectMapper objectMapper) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Returns the author's "about" text (if present) followed by their article titles.
     */
    public List<String> getAuthorHistory(String authorName) {
        if (authorName == null || authorName.isBlank()) {
            throw new IllegalArgumentException("Author name cannot be null or empty");
        }
        String author = URLEncoder.encode(authorName, StandardCharsets.UTF_8);
        List<String> history = new ArrayList<>();

        for (JsonNode user : fetchAllPages(BASE_URL + ARTICLE_USERS_ENDPOINT + author)) {
            addIfPresent(history, textOf(user, "about"));
        }

        for (JsonNode article : fetchAllPages(BASE_URL + ARTICLES_ENDPOINT + author)) {
            String title = textOf(article, "title");
            addIfPresent(history, title.isEmpty() ? textOf(article, "story_title") : title);
        }

        return history;
    }

    /** Collects the "data" records from every page of an endpoint. */
    private List<JsonNode> fetchAllPages(String url) {
        List<JsonNode> records = new ArrayList<>();
        int page = 1;
        int totalPages;

        do {
            JsonNode root = parse(fetchData(url + "&page=" + page));
            JsonNode data = root.path("data");
            JsonNode pageCount = root.path("total_pages");
            // Fail loudly: an unexpected body must not look like "no results"
            if (!data.isArray() || !pageCount.canConvertToInt()) {
                throw new IllegalStateException("Unexpected response from " + url + "&page=" + page);
            }
            data.forEach(records::add);
            totalPages = pageCount.asInt();
            page++;
        } while (page <= totalPages);

        return records;
    }

    /** Performs an HTTP GET and returns the response body. */
    protected String fetchData(String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        try {
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "GET " + url + " failed with status " + response.statusCode());
            }
            return response.body();
        } catch (IOException e) {
            throw new UncheckedIOException("GET " + url + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling " + url, e);
        }
    }

    private JsonNode parse(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (IOException e) {
            throw new UncheckedIOException("Invalid JSON response", e);
        }
    }

    /** Returns the field's text, or an empty string if it is missing or null. */
    private static String textOf(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asText() : "";
    }

    private static void addIfPresent(List<String> history, String value) {
        if (!value.isEmpty()) {
            history.add(value);
        }
    }
}