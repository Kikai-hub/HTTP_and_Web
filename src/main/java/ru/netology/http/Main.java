package ru.netology.http;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentLinkedQueue;

public class Main {
    private static final int PORT = 9999;

    public static void main(String[] args) {
        final var server = new Server();
        final var messages = new ConcurrentLinkedQueue<String>();

        server.addHandler("GET", "/messages", (request, responseStream) -> {
            final var body = String.join("\n", messages).getBytes(StandardCharsets.UTF_8);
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
            messages.add(new String(request.getBody(), StandardCharsets.UTF_8));
            responseStream.write((
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Length: 0\r\n" +
                            "Connection: close\r\n" +
                            "\r\n"
            ).getBytes(StandardCharsets.UTF_8));
            responseStream.flush();
        });

        server.listen(PORT);
    }
}
