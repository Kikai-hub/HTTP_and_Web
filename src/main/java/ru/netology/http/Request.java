package ru.netology.http;

import org.apache.http.NameValuePair;
import org.apache.http.client.utils.URLEncodedUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class Request {
    private final String method;
    private final String path;
    private final String queryString;
    private final List<String> headers;
    private final byte[] body;

    public Request(String method, String path, String queryString, List<String> headers, byte[] body) {
        this.method = method;
        this.path = path;
        this.queryString = queryString;
        this.headers = headers;
        this.body = body;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public String getQueryString() {
        return queryString;
    }

    public List<String> getHeaders() {
        return headers;
    }

    public byte[] getBody() {
        return body;
    }

    public Optional<String> getHeader(String name) {
        final var prefix = name + ":";
        return headers.stream()
                .filter(header -> header.regionMatches(true, 0, prefix, 0, prefix.length()))
                .map(header -> header.substring(prefix.length()).trim())
                .findFirst();
    }

    public List<NameValuePair> getQueryParams() {
        return URLEncodedUtils.parse(queryString, StandardCharsets.UTF_8);
    }

    public Optional<String> getQueryParam(String name) {
        return getQueryParams().stream()
                .filter(param -> param.getName().equals(name))
                .map(NameValuePair::getValue)
                .findFirst();
    }

    public List<NameValuePair> getPostParams() {
        if (!isFormUrlEncoded()) {
            return List.of();
        }
        return URLEncodedUtils.parse(new String(body, StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    public List<String> getPostParam(String name) {
        return getPostParams().stream()
                .filter(param -> param.getName().equals(name))
                .map(NameValuePair::getValue)
                .collect(Collectors.toList());
    }

    private boolean isFormUrlEncoded() {
        return getHeader("Content-Type")
                .map(value -> value.startsWith("application/x-www-form-urlencoded"))
                .orElse(false);
    }
}
