
package com.bory.weaver.pojo.user.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.user.res.vo.UserInfoResult;

import java.util.List;

public class DepartmentUserResultVo
extends MessageResult {
    private List<UserInfoResult> user;

    public List<UserInfoResult> getUser() {
        return this.user;
    }

    public void setUser(List<UserInfoResult> user) {
        this.user = user;
    }
}

