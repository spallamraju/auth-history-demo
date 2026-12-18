AUTHOR HISTORY - JAVA TAKE-HOME
===============================

1. OVERVIEW
getAuthorHistory(authorName) returns a list containing the author's "about"
text followed by the titles of their articles. Data is read with HTTP GET from:
  https://jsonmock.hackerrank.com/api/article_users?username=<authorName>
  https://jsonmock.hackerrank.com/api/articles?author=<authorName>

2. SETUP
Requirements: JDK 17 or later, Maven, internet access.
Libraries: java.net.http.HttpClient (JDK), Jackson databind, JUnit 5.

Project layout:
  pom.xml
  src/main/java/org/example/AuthorHistoryService.java
  src/main/java/org/example/Main.java
  src/test/java/org/example/AuthorHistoryServiceTest.java

Run the tests:        mvn clean test
Run the application:  run org.example.Main from the IDE

3. APPROACH
- Validate that the author name is not null or blank, then URL-encode it.
- One method, fetchAllPages, serves both endpoints. It adds &page=n and
  continues until total_pages is reached.
- Store "about" only if it is not empty or null.
- For each article use "title"; if empty or null use "story_title"; if both
  are empty or null, skip the record.
- JSON is read as a Jackson tree (JsonNode), so no response classes are needed.
- Requests have connection and request timeouts. A non-200 status, a network
  error or an unexpected response throws an exception.

4. TESTING
JUnit 5 tests cover: result order, title fallback, empty or null "about",
pagination, URL encoding, invalid author name, invalid JSON, unexpected
response shape and non-200 status. Most tests override fetchData to return
fixed JSON, so they do not call the live API.

5. AI TOOLS USED
Claude (Anthropic) was used to:
- set up pom.xml
- write the HTTP client code and refactor it into AuthorHistoryService
- explain the console output (JSON unicode escapes)
- write the unit tests
- review the code against the requirements and handle edge cases
- draft this README

6. KNOWN LIMITATIONS
- No retries. If any page fails, the whole call fails and no partial history
  is returned.
- Requests run one after another, so authors with many pages take longer.
- HTML tags in "about" (for example <p>) are returned unchanged.
- A value containing only spaces is kept, as only empty or null are excluded.
- The base URL is fixed in the code and cannot be configured.