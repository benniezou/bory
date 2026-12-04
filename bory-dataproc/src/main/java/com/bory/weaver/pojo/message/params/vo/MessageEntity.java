
package com.bory.weaver.pojo.message.params.vo;

import java.io.Serializable;

public class MessageEntity
implements Serializable {
    private String id;
    private String name;
    private String pcUrl;
    private String h5Url;

    public MessageEntity() {
    }

    public MessageEntity(String id, String name, String pcUrl, String h5Url) {
        this.id = id;
        this.name = name;
        this.pcUrl = pcUrl;
        this.h5Url = h5Url;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPcUrl() {
        return this.pcUrl;
    }

    public void setPcUrl(String pcUrl) {
        this.pcUrl = pcUrl;
    }

    public String getH5Url() {
        return this.h5Url;
    }

    public void setH5Url(String h5Url) {
        this.h5Url = h5Url;
    }
}

