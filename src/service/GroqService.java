package service;

import exceptions.VcsException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class GroqService {

    private static final String API_URL = "https://api.groq.com/openai/v1/chat/completions";

    private static final String MODEL = "openai/gpt-oss-20b";

    private final HttpClient httpClient;

    public GroqService() {
        httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public String sendMessage(String systemPrompt, String userPrompt) {

        String apiKey = System.getenv("GROQ_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            throw new VcsException("GROQ_API_KEY is missing. Please configure your API key.");
        }

        String requestBody =
                "{"
                        + "\"model\":\"" + MODEL + "\","
                        + "\"messages\":["
                        + "{"
                        + "\"role\":\"system\","
                        + "\"content\":\"" + escapeJson(systemPrompt) + "\""
                        + "},"
                        + "{"
                        + "\"role\":\"user\","
                        + "\"content\":\"" + escapeJson(userPrompt) + "\""
                        + "}"
                        + "]"
                        + "}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            int statusCode = response.statusCode();

            if (statusCode == 401) {
                throw new VcsException("Groq API key is invalid or unauthorized.");
            }

            if (statusCode == 429) {
                throw new VcsException("Groq request limit reached. Please try again later.");
            }

            if (statusCode < 200 || statusCode >= 300) {
                throw new VcsException(
                        "Groq API error. HTTP status: " + statusCode
                                + "\nDetails: " + response.body()
                );
            }

            String content = extractContent(response.body());

            if (content == null || content.isBlank()) {
                throw new VcsException("Groq returned an empty response.");
            }

            return content.trim();

        } catch (java.net.http.HttpTimeoutException e) {
            throw new VcsException("Groq request timed out after 30 seconds.");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new VcsException("Groq request was interrupted.");

        } catch (IOException e) {
            throw new VcsException("Could not connect to Groq. Check your internet connection.");
        }
    }

    private String escapeJson(String text) {

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {

            char c = text.charAt(i);

            switch (c) {
                case '"':
                    result.append("\\\"");
                    break;

                case '\\':
                    result.append("\\\\");
                    break;

                case '\n':
                    result.append("\\n");
                    break;

                case '\r':
                    result.append("\\r");
                    break;

                case '\t':
                    result.append("\\t");
                    break;

                default:
                    result.append(c);
            }
        }

        return result.toString();
    }

    private String extractContent(String json) {

        String key = "\"content\"";
        int keyIndex = json.indexOf(key);

        if (keyIndex == -1) {
            return null;
        }

        int colonIndex = json.indexOf(':', keyIndex + key.length());

        if (colonIndex == -1) {
            return null;
        }

        int start = colonIndex + 1;

        while (start < json.length()
                && Character.isWhitespace(json.charAt(start))) {
            start++;
        }

        if (start >= json.length() || json.charAt(start) != '"') {
            return null;
        }

        StringBuilder result = new StringBuilder();
        boolean escaped = false;

        for (int i = start + 1; i < json.length(); i++) {

            char c = json.charAt(i);

            if (escaped) {

                switch (c) {
                    case '"':
                        result.append('"');
                        break;

                    case '\\':
                        result.append('\\');
                        break;

                    case '/':
                        result.append('/');
                        break;

                    case 'n':
                        result.append('\n');
                        break;

                    case 'r':
                        result.append('\r');
                        break;

                    case 't':
                        result.append('\t');
                        break;

                    case 'b':
                        result.append('\b');
                        break;

                    case 'f':
                        result.append('\f');
                        break;

                    case 'u':
                        if (i + 4 >= json.length()) {
                            return null;
                        }

                        String hex = json.substring(i + 1, i + 5);

                        try {
                            result.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException e) {
                            return null;
                        }

                        i += 4;
                        break;

                    default:
                        return null;
                }

                escaped = false;

            } else if (c == '\\') {

                escaped = true;

            } else if (c == '"') {

                return result.toString();

            } else {

                result.append(c);
            }
        }

        return null;
    }
}
