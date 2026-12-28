
package com.bory.weaver.pojo.user.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.user.res.vo.UserInfoResult;

import java.util.List;

public class UserResultVo
extends MessageResult {
    private List<UserInfoResult> data;
    private UserInfoResult user;

    public UserInfoResult getUser() {
        return this.user;
    }

    public void setUser(UserInfoResult user) {
        this.user = user;
    }

    public List<UserInfoResult> getData() {
        return this.data;
    }

    public void setData(List<UserInfoResult> data) {
        this.data = data;
    }
}

