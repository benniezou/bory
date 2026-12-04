
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FlowUserDataMap
implements Serializable {
    private String UserName;
    private String userId;

    public String getUserName() {
        return this.UserName;
    }

    public void setUserName(String userName) {
        this.UserName = userName;
    }

    public String getUserId() {
        return this.userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }
}

