
package com.bory.weaver.pojo.basicserver.res;

import com.bory.weaver.pojo.basicserver.res.vo.AccountVo;

import java.io.Serializable;

public class BasicResultVo
implements Serializable {
    private int code;
    private String msg;
    private boolean status;
    private AccountVo data;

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

    public AccountVo getData() {
        return this.data;
    }

    public void setData(AccountVo data) {
        this.data = data;
    }
}

