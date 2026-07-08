package ru.netology.http;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;

public class Main {
    private static final int PORT = 9999;

    public static void main(String[] args) {
        final var server = new Server();
        final var messages = new ConcurrentLinkedQueue<String>();

        server.addHandler("GET", "/messages", (request, responseStream) -> {
            var visible = new ArrayList<>(messages);
            final var last = request.getQueryParam("last").map(Integer::parseInt);
            if (last.isPresent() && last.get() < visible.size()) {
                visible = new ArrayList<>(visible.subList(visible.size() - last.get(), visible.size()));
            }
            final var body = String.join("\n", visible).getBytes(StandardCharsets.UTF_8);
            responseStream.write((
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: text/plain\r\n" +
                            "Content-Length: " + body.length + "\r\n" +
                            "Connection: close\r\n" +
                            "\r\n"
            ).getBytes(StandardCharsets.UTF_8));
            responseStream.write(body);
            responseStream.flush();
        });

        server.addHandler("POST", "/messages", (request, responseStream) -> {
            final var textParams = request.getPostParam("text");
            final var text = textParams.isEmpty()
                    ? new String(request.getBody(), StandardCharsets.UTF_8)
                    : textParams.get(0);
            messages.add(text);
            responseStream.write((
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Length: 0\r\n" +
                            "Connection: close\r\n" +
                            "\r\n"
            ).getBytes(StandardCharsets.UTF_8));
            responseStream.flush();
        });

        server.addHandler("POST", "/upload", (request, responseStream) -> {
            final var summary = request.getParts().stream()
                    .map(part -> part.isFile()
                            ? part.getName() + "=" + part.getFileName() + " (" + part.getContent().length + " bytes)"
                            : part.getName() + "=" + part.getString())
                    .collect(Collectors.joining("\n"))
                    .getBytes(StandardCharsets.UTF_8);
            responseStream.write((
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: text/plain\r\n" +
                            "Content-Length: " + summary.length + "\r\n" +
                            "Connection: close\r\n" +
                            "\r\n"
            ).getBytes(StandardCharsets.UTF_8));
            responseStream.write(summary);
            responseStream.flush();
        });

        server.listen(PORT);
    }
}
