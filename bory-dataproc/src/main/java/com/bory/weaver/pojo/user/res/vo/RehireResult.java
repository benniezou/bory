
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;

public class RehireResult
implements Serializable {
    private String keyValue;
    private Long id;
    private String operate;
    private String status;
    private String errcode;
    private boolean needRepush;

    public String getKeyValue() {
        return this.keyValue;
    }

    public void setKeyValue(String keyValue) {
        this.keyValue = keyValue;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getOperate() {
        return this.operate;
    }

    public void setOperate(String operate) {
        this.operate = operate;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getErrcode() {
        return this.errcode;
    }

    public void setErrcode(String errcode) {
        this.errcode = errcode;
    }

    public boolean isNeedRepush() {
        return this.needRepush;
    }

    public void setNeedRepush(boolean needRepush) {
        this.needRepush = needRepush;
    }
}

