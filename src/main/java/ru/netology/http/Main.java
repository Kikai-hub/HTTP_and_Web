package ru.netology.http;

public class Main {
    private static final int PORT = 9999;

    public static void main(String[] args) {
        final var server = new Server();
        server.listen(PORT);
    }
}
