
package com.bory.weaver.pojo.architecture.res;

import com.bory.weaver.pojo.architecture.res.vo.ArchitectureEmployeeVo;

import java.util.List;

public class ArchitectureEmployeeResultVo {
    private int code;
    private String msg;
    private boolean status;
    private List<ArchitectureEmployeeVo> data;

    public int getCode() {
        return this.code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return this.msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public boolean isStatus() {
        return this.status;
    }

    public void setStatus(boolean status) {
        this.status = status;
    }

    public List<ArchitectureEmployeeVo> getData() {
        return this.data;
    }

    public void setData(List<ArchitectureEmployeeVo> data) {
        this.data = data;
    }
}

