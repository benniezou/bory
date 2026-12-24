
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;

public class FormDeleteVo
implements Serializable {
    private String msg;
    private boolean isSuccess;

    public String getMsg() {
        return this.msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public boolean getIsSuccess() {
        return this.isSuccess;
    }

    public void setIsSuccess(boolean success) {
        this.isSuccess = success;
    }
}

