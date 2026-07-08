package ru.netology.http;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    private static final int THREAD_POOL_SIZE = 64;
    private static final Path PUBLIC_ROOT = Path.of(".", "public").normalize();
    private static final int REQUEST_LINE_LIMIT = 4096;

    private final ExecutorService threadPool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);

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

            final var requestLine = readRequestLine(in);
            if (requestLine == null) {
                sendResponse(out, 400, "Bad Request", "text/plain", new byte[0]);
                return;
            }

            final var parts = requestLine.split(" ");
            if (parts.length != 3) {
                sendResponse(out, 400, "Bad Request", "text/plain", new byte[0]);
                return;
            }

            final var path = parts[1];
            handleStaticFile(path, out);
        } catch (IOException e) {
            e.printStackTrace();
        }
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

    private String readRequestLine(BufferedInputStream in) throws IOException {
        in.mark(REQUEST_LINE_LIMIT);
        final var buffer = new byte[REQUEST_LINE_LIMIT];
        final var read = in.read(buffer);
        if (read == -1) {
            return null;
        }

        final var crlf = new byte[]{'\r', '\n'};
        final var requestLineEnd = indexOf(buffer, crlf, 0, read);
        if (requestLineEnd == -1) {
            return null;
        }

        in.reset();
        in.skip(requestLineEnd + crlf.length);
        return new String(Arrays.copyOf(buffer, requestLineEnd), StandardCharsets.UTF_8);
    }

    private static int indexOf(byte[] array, byte[] target, int start, int max) {
        outer:
        for (int i = start; i <= max - target.length; i++) {
            for (int j = 0; j < target.length; j++) {
                if (array[i + j] != target[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
