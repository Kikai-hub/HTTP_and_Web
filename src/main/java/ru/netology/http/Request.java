package ru.netology.http;

import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.FileUpload;
import org.apache.commons.fileupload.FileUploadException;
import org.apache.commons.fileupload.RequestContext;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.http.NameValuePair;
import org.apache.http.client.utils.URLEncodedUtils;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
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

    private List<Part> parts;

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

    public synchronized List<Part> getParts() {
        if (parts == null) {
            parts = parseParts();
        }
        return parts;
    }

    public List<Part> getPart(String name) {
        return getParts().stream()
                .filter(part -> part.getName().equals(name))
                .collect(Collectors.toList());
    }

    private List<Part> parseParts() {
        final var contentType = getHeader("Content-Type").orElse("");
        if (!contentType.startsWith("multipart/form-data")) {
            return List.of();
        }
        try {
            final var upload = new FileUpload(new DiskFileItemFactory());
            final List<FileItem> items = upload.parseRequest(new ByteArrayRequestContext(body, contentType));
            return items.stream().map(Part::new).collect(Collectors.toList());
        } catch (FileUploadException e) {
            throw new IllegalStateException("Failed to parse multipart/form-data body", e);
        }
    }

    private static class ByteArrayRequestContext implements RequestContext {
        private final byte[] body;
        private final String contentType;

        private ByteArrayRequestContext(byte[] body, String contentType) {
            this.body = body;
            this.contentType = contentType;
        }

        @Override
        public String getCharacterEncoding() {
            return StandardCharsets.UTF_8.name();
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(body);
        }
    }
}
