package ru.netology.http;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    private static final int THREAD_POOL_SIZE = 64;
    private static final Path PUBLIC_ROOT = Path.of(".", "public").normalize();
    private static final String CONTENT_LENGTH_HEADER = "Content-Length:";

    private final ExecutorService threadPool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
    private final Map<String, Map<String, Handler>> handlers = new ConcurrentHashMap<>();

    public void addHandler(String method, String path, Handler handler) {
        handlers.computeIfAbsent(method, m -> new ConcurrentHashMap<>()).put(path, handler);
    }

    public void listen(int port) {
        try (final var serverSocket = new ServerSocket(port)) {
            System.out.println("Server listening on port " + port);
            while (!serverSocket.isClosed()) {
                final var socket = serverSocket.accept();
                threadPool.submit(() -> handleConnection(socket));
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to start server on port " + port, e);
        } finally {
            threadPool.shutdown();
        }
    }

    private void handleConnection(Socket socket) {
        try (socket;
             final var in = new BufferedInputStream(socket.getInputStream());
             final var out = new BufferedOutputStream(socket.getOutputStream())) {

            final var requestLine = readLine(in);
            if (requestLine == null || requestLine.isBlank()) {
                sendResponse(out, 400, "Bad Request", "text/plain", new byte[0]);
                return;
            }

            final var parts = requestLine.split(" ");
            if (parts.length != 3) {
                sendResponse(out, 400, "Bad Request", "text/plain", new byte[0]);
                return;
            }

            final var method = parts[0];
            final var rawPath = parts[1];
            final var queryIndex = rawPath.indexOf('?');
            final var path = queryIndex == -1 ? rawPath : rawPath.substring(0, queryIndex);
            final var query = queryIndex == -1 ? "" : rawPath.substring(queryIndex + 1);

            final var headers = new ArrayList<String>();
            String headerLine;
            while ((headerLine = readLine(in)) != null && !headerLine.isEmpty()) {
                headers.add(headerLine);
            }

            final var body = readBody(in, headers);
            final var request = new Request(method, path, query, headers, body);

            final var handler = handlers.getOrDefault(method, Map.of()).get(path);
            if (handler != null) {
                handler.handle(request, out);
                return;
            }

            handleStaticFile(path, out);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private byte[] readBody(InputStream in, List<String> headers) throws IOException {
        final var contentLength = headers.stream()
                .filter(header -> header.regionMatches(true, 0, CONTENT_LENGTH_HEADER, 0, CONTENT_LENGTH_HEADER.length()))
                .map(header -> header.substring(CONTENT_LENGTH_HEADER.length()).trim())
                .findFirst()
                .map(Integer::parseInt)
                .orElse(0);

        if (contentLength <= 0) {
            return new byte[0];
        }
        return in.readNBytes(contentLength);
    }

    private void handleStaticFile(String path, BufferedOutputStream out) throws IOException {
        final var filePath = resolveSafely(path);
        if (filePath == null || !Files.isRegularFile(filePath)) {
            sendResponse(out, 404, "Not Found", "text/plain", new byte[0]);
            return;
        }

        final var mimeType = Files.probeContentType(filePath);
        final var contentType = mimeType != null ? mimeType : "application/octet-stream";

        if (filePath.getFileName().toString().equals("classic.html")) {
            final var template = Files.readString(filePath, StandardCharsets.UTF_8);
            final var content = template.replace("{time}", LocalDateTime.now().toString())
                    .getBytes(StandardCharsets.UTF_8);
            sendResponse(out, 200, "OK", contentType, content);
            return;
        }

        final var content = Files.readAllBytes(filePath);
        sendResponse(out, 200, "OK", contentType, content);
    }

    private Path resolveSafely(String requestPath) {
        final var cleaned = requestPath.equals("/") ? "/index.html" : requestPath;
        final var resolved = PUBLIC_ROOT.resolve("." + cleaned).normalize();
        if (!resolved.startsWith(PUBLIC_ROOT)) {
            return null;
        }
        return resolved;
    }

    private void sendResponse(BufferedOutputStream out, int statusCode, String statusText,
                               String contentType, byte[] content) throws IOException {
        out.write((
                "HTTP/1.1 " + statusCode + " " + statusText + "\r\n" +
                        "Content-Type: " + contentType + "\r\n" +
                        "Content-Length: " + content.length + "\r\n" +
                        "Connection: close\r\n" +
                        "\r\n"
        ).getBytes(StandardCharsets.UTF_8));
        out.write(content);
        out.flush();
    }

    private String readLine(InputStream in) throws IOException {
        final var buffer = new ByteArrayOutputStream();
        int previous = -1;
        int current;
        while ((current = in.read()) != -1) {
            if (previous == '\r' && current == '\n') {
                final var bytes = buffer.toByteArray();
                return new String(bytes, 0, bytes.length - 1, StandardCharsets.UTF_8);
            }
            buffer.write(current);
            previous = current;
        }
        return buffer.size() == 0 ? null : buffer.toString(StandardCharsets.UTF_8);
    }
}
