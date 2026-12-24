
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;

public class UserCreate
implements Serializable {
    private Long userId;

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }
}

