
package com.bory.weaver.pojo.position;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.dept.res.DeptInfo;

import java.util.List;

public class PositionList
extends MessageResult {
    private List<DeptInfo> position;

    public List<DeptInfo> getPosition() {
        return this.position;
    }

    public void setPosition(List<DeptInfo> position) {
        this.position = position;
    }
}

