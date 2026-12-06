package io.github.katarem.remhome.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** HTTP client for tests against the real server started by {@link HeaderModeServerIntegrationTest}. */
public final class ServerHttp {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final Pattern STATUS_LINE = Pattern.compile("^HTTP/1\\.1 (\\d{3}) ");

    private final int port;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .proxy(HttpClient.Builder.NO_PROXY)
            .connectTimeout(TIMEOUT)
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    public ServerHttp(int port) {
        this.port = port;
    }

    /** Status and body of a response read from the socket. */
    public record RawResponse(int status, String headers, String body) {}

    /**
     * Sends a GET with exactly this request target and these headers, byte for byte (no client-side normalization of
     * the path or the header names), and reads the response until the server closes the connection.
     */
    public RawResponse rawGet(String requestTarget, Map<String, String> headers) {
        var request = new StringBuilder()
                .append("GET ")
                .append(requestTarget)
                .append(" HTTP/1.1\r\n")
                .append("Host: 127.0.0.1:")
                .append(port)
                .append("\r\n")
                .append("Connection: close\r\n");
        if (headers.keySet().stream().noneMatch("Accept"::equalsIgnoreCase)) {
            request.append("Accept: application/json\r\n");
        }
        headers.forEach(
                (name, value) -> request.append(name).append(": ").append(value).append("\r\n"));
        request.append("\r\n");
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), (int) TIMEOUT.toMillis());
            socket.setSoTimeout((int) TIMEOUT.toMillis());
            socket.getOutputStream().write(request.toString().getBytes(StandardCharsets.ISO_8859_1));
            socket.getOutputStream().flush();
            var received = new ByteArrayOutputStream();
            socket.getInputStream().transferTo(received);
            return parse(received.toString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static RawResponse parse(String response) {
        var matcher = STATUS_LINE.matcher(response);
        if (!matcher.find()) {
            throw new IllegalStateException("Not an HTTP/1.1 response: " + response);
        }
        var headersEnd = response.indexOf("\r\n\r\n");
        var headers = headersEnd < 0 ? response : response.substring(0, headersEnd);
        var body = headersEnd < 0 ? "" : response.substring(headersEnd + 4);
        if (headers.toLowerCase(Locale.ROOT).contains("transfer-encoding: chunked")) {
            body = decodeChunked(body);
        }
        return new RawResponse(Integer.parseInt(matcher.group(1)), headers, body);
    }

    /** Joins the chunks of a {@code Transfer-Encoding: chunked} body (the sizes count UTF-8 bytes). */
    private static String decodeChunked(String chunkedBody) {
        var bytes = chunkedBody.getBytes(StandardCharsets.UTF_8);
        var decoded = new ByteArrayOutputStream();
        var position = 0;
        while (position < bytes.length) {
            var lineEnd = indexOfCrLf(bytes, position);
            var size = Integer.parseInt(
                    new String(bytes, position, lineEnd - position, StandardCharsets.US_ASCII).split(";")[0].trim(),
                    16);
            if (size == 0) {
                break;
            }
            decoded.write(bytes, lineEnd + 2, size);
            position = lineEnd + 2 + size + 2;
        }
        return decoded.toString(StandardCharsets.UTF_8);
    }

    private static int indexOfCrLf(byte[] bytes, int from) {
        for (var index = from; index < bytes.length - 1; index++) {
            if (bytes[index] == '\r' && bytes[index + 1] == '\n') {
                return index;
            }
        }
        throw new IllegalStateException("Truncated chunked body");
    }

    /**
     * Uploads {@code content} as the multipart part {@code file}, as the browser does with {@code FormData}, with the
     * CSRF token the SPA sends.
     */
    public HttpResponse<String> putMultipartFile(
            String path, String fileName, byte[] content, Map<String, String> headers)
            throws IOException, InterruptedException {
        var boundary = "rem-home-" + UUID.randomUUID();
        var head = ("--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                        + "Content-Type: application/octet-stream\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8);
        var tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        var csrfToken = UUID.randomUUID().toString();
        var request = HttpRequest.newBuilder(uri(path))
                .timeout(TIMEOUT)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("Accept", "application/json")
                .header("Cookie", "XSRF-TOKEN=" + csrfToken)
                .header("X-XSRF-TOKEN", csrfToken)
                .PUT(HttpRequest.BodyPublishers.concat(
                        HttpRequest.BodyPublishers.ofByteArray(head),
                        HttpRequest.BodyPublishers.ofByteArray(content),
                        HttpRequest.BodyPublishers.ofByteArray(tail)));
        headers.forEach(request::header);
        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Sends {@code json} with the CSRF token the SPA sends. */
    public HttpResponse<String> postJson(String path, String json, Map<String, String> headers)
            throws IOException, InterruptedException {
        var csrfToken = UUID.randomUUID().toString();
        var request = HttpRequest.newBuilder(uri(path))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Cookie", "XSRF-TOKEN=" + csrfToken)
                .header("X-XSRF-TOKEN", csrfToken)
                .POST(HttpRequest.BodyPublishers.ofString(json));
        headers.forEach(request::header);
        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    public URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
