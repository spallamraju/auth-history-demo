package org.example;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorHistoryServiceTest {

    private static final String EMPTY = "{\"total_pages\":0,\"data\":[]}";

    private final List<String> requestedUrls = new ArrayList<>();

    /** Replaces the HTTP call with canned responses. */
    private AuthorHistoryService serviceReturning(Function<String, String> responses) {
        return new AuthorHistoryService() {
            @Override
            public String fetchData(String url) {
                requestedUrls.add(url);
                return responses.apply(url);
            }
        };
    }

    private static String page(int totalPages, String records) {
        return "{\"total_pages\":" + totalPages + ",\"data\":[" + records + "]}";
    }

    @Test
    void returnsAboutFollowedByTitles() {
        var service = serviceReturning(url -> url.contains("article_users")
                ? page(1, "{\"about\":\"day\\u003Cp\\u003Enight\"}")
                : page(1, "{\"title\":\"First\"},{\"title\":\"Second\"}"));

        assertEquals(List.of("day<p>night", "First", "Second"), service.getAuthorHistory("epaga"));
    }

    @Test
    void fallsBackToStoryTitleAndSkipsRecordsWithNeither() {
        var service = serviceReturning(url -> url.contains("article_users")
                ? EMPTY
                : page(1, "{\"title\":null,\"story_title\":\"A\"},"
                + "{\"title\":\"\",\"story_title\":\"B\"},"
                + "{\"title\":null,\"story_title\":null},"
                + "{\"title\":\"\",\"story_title\":\"\"},"
                + "{}"));

        assertEquals(List.of("A", "B"), service.getAuthorHistory("epaga"));
    }

    @Test
    void skipsEmptyOrNullAbout() {
        for (String about : List.of("\"\"", "null")) {
            var service = serviceReturning(url -> url.contains("article_users")
                    ? page(1, "{\"about\":" + about + "}")
                    : EMPTY);

            assertTrue(service.getAuthorHistory("epaga").isEmpty());
        }
    }

    @Test
    void fetchesEveryPageOfArticles() {
        var service = serviceReturning(url -> {
            if (url.contains("article_users")) {
                return EMPTY;
            }
            return page(2, url.endsWith("page=1") ? "{\"title\":\"One\"}" : "{\"title\":\"Two\"}");
        });

        assertEquals(List.of("One", "Two"), service.getAuthorHistory("epaga"));
        assertEquals(3, requestedUrls.size());
    }

    @Test
    void encodesAuthorName() {
        serviceReturning(url -> EMPTY).getAuthorHistory("a b&c");

        assertTrue(requestedUrls.get(0).endsWith("username=a+b%26c&page=1"));
        assertTrue(requestedUrls.get(1).endsWith("author=a+b%26c&page=1"));
    }

    @Test
    void rejectsMissingAuthorName() {
        var service = serviceReturning(url -> EMPTY);

        assertThrows(IllegalArgumentException.class, () -> service.getAuthorHistory(null));
        assertThrows(IllegalArgumentException.class, () -> service.getAuthorHistory("  "));
        assertTrue(requestedUrls.isEmpty());
    }

    @Test
    void throwsOnInvalidJson() {
        var service = serviceReturning(url -> "not json");

        assertThrows(java.io.UncheckedIOException.class, () -> service.getAuthorHistory("epaga"));
    }

    @Test
    void throwsOnUnexpectedResponseShape() {
        for (String body : List.of("", "{}", "{\"total_pages\":1,\"data\":null}", "{\"data\":[]}")) {
            var service = serviceReturning(url -> body);

            assertThrows(IllegalStateException.class, () -> service.getAuthorHistory("epaga"), body);
        }
    }

    @Test
    void throwsOnNon200Status() throws java.io.IOException {
        var server = com.sun.net.httpserver.HttpServer.create(
                new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";

            assertThrows(IllegalStateException.class, () -> new AuthorHistoryService().fetchData(url));
        } finally {
            server.stop(0);
        }
    }
}