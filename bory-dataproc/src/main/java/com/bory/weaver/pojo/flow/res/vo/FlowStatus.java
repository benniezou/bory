
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowStatus
implements Serializable {
    private Integer code;
    private String desc;

    public Integer getCode() {
        return this.code;
    }

    public void setCode(Integer code) {
        this.code = code;
    }

    public String getDesc() {
        return this.desc;
    }

    public void setDesc(String desc) {
        this.desc = desc;
    }
}

