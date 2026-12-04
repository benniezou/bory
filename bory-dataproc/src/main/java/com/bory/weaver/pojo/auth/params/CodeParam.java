
package com.bory.weaver.pojo.auth.params;

import java.io.Serializable;

public class CodeParam
implements Serializable {
    private String corpId;
    private String responseType;
    private String state;

    public CodeParam() {
    }

    public CodeParam(String corpId, String responseType, String state) {
        this.corpId = corpId;
        this.responseType = responseType;
        this.state = state;
    }

    public String getCorpId() {
        return this.corpId;
    }

    public void setCorpId(String corpId) {
        this.corpId = corpId;
    }

    public String getResponseType() {
        return this.responseType;
    }

    public void setResponseType(String responseType) {
        this.responseType = responseType;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getState() {
        return this.state;
    }
}

