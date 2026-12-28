
package com.bory.weaver.pojo.architecture.res.vo;

import java.io.Serializable;

public class ArchitectureUrlVo
implements Serializable {
    private String url;
    private String meaning;

    public String getUrl() {
        return this.url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getMeaning() {
        return this.meaning;
    }

    public void setMeaning(String meaning) {
        this.meaning = meaning;
    }
}

