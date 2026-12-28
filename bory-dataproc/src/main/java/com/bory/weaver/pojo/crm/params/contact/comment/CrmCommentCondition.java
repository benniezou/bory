
package com.bory.weaver.pojo.crm.params.contact.comment;

import java.io.Serializable;

public class CrmCommentCondition
implements Serializable {
    private String id;
    private String type;
    private String value;
    private String operate;

    public CrmCommentCondition() {
    }

    public CrmCommentCondition(String id, String type, String value) {
        this.id = id;
        this.type = type;
        this.value = value;
    }

    public CrmCommentCondition(String id, String type, String value, String operate) {
        this.id = id;
        this.type = type;
        this.value = value;
        this.operate = operate;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getValue() {
        return this.value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getOperate() {
        return this.operate;
    }

    public void setOperate(String operate) {
        this.operate = operate;
    }
}

