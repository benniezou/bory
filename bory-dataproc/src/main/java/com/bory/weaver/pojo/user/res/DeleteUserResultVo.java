
package com.bory.weaver.pojo.user.res;

import com.bory.weaver.pojo.MessageResult;

import java.util.List;

public class DeleteUserResultVo
extends MessageResult {
    private List<Long> data;

    public List<Long> getData() {
        return this.data;
    }

    public void setData(List<Long> data) {
        this.data = data;
    }
}

