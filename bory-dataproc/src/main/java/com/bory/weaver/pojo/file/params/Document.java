
package com.bory.weaver.pojo.file.params;

import com.bory.weaver.pojo.file.res.vo.Author;

import java.io.Serializable;

public class Document
implements Serializable {
    private String id;
    private String contentType;
    private Author author;
    private String name;
    private String summary;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getContentType() {
        return this.contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public Author getAuthor() {
        return this.author;
    }

    public void setAuthor(Author author) {
        this.author = author;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSummary() {
        return this.summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }
}

