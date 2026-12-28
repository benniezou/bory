
package com.bory.weaver.pojo.user.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.user.res.vo.UserField;

public class UserFieldResultVo
extends MessageResult {
    private UserField data;

    public UserField getData() {
        return this.data;
    }

    public void setData(UserField data) {
        this.data = data;
    }
}

