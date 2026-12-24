
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;

public class FormSaveVo
implements Serializable {
    private FormSaveDataVo data;
    private String status;
    private boolean isSuccess;

    public FormSaveDataVo getData() {
        return this.data;
    }

    public void setData(FormSaveDataVo data) {
        this.data = data;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isSuccess() {
        return this.isSuccess;
    }

    public void setSuccess(boolean success) {
        this.isSuccess = success;
    }
}

