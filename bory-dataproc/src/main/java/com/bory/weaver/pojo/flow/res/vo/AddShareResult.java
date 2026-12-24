
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class AddShareResult
implements Serializable {
    private String sourceId;
    private String result;
    private String msg;

    public String getSourceId() {
        return this.sourceId;
    }

    public void setSourceId(String sourceId) {
        this.sourceId = sourceId;
    }

    public String getResult() {
        return this.result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getMsg() {
        return this.msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }
}

