
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowCreator
implements Serializable {
    private Long userid;
    private String username;

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public String getUsername() {
        return this.username;
    }

    public void setUsername(String username) {
        this.username = username;
    }
}

