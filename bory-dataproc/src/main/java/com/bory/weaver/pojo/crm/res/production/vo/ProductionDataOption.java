
package com.bory.weaver.pojo.crm.res.production.vo;

import java.io.Serializable;

public class ProductionDataOption
implements Serializable {
    private String id;
    private String optionId;
    private String content;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOptionId() {
        return this.optionId;
    }

    public void setOptionId(String optionId) {
        this.optionId = optionId;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}

