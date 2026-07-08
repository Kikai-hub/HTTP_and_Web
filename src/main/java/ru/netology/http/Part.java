package ru.netology.http;

import org.apache.commons.fileupload.FileItem;

import java.nio.charset.StandardCharsets;

public class Part {
    private final String name;
    private final String fileName;
    private final String contentType;
    private final boolean file;
    private final byte[] content;

    Part(FileItem fileItem) {
        this.name = fileItem.getFieldName();
        this.fileName = fileItem.getName();
        this.contentType = fileItem.getContentType();
        this.file = !fileItem.isFormField();
        this.content = fileItem.get();
    }

    public String getName() {
        return name;
    }

    public boolean isFile() {
        return file;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getContent() {
        return content;
    }

    public String getString() {
        return new String(content, StandardCharsets.UTF_8);
    }
}
