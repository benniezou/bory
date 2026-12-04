
package com.bory.weaver.pojo.yunqiao.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.yunqiao.res.vo.ThirdEmployeeData;

import java.util.List;

public class ThirdEmployeeResultVo
extends MessageResult {
    private List<ThirdEmployeeData> data;

    public List<ThirdEmployeeData> getData() {
        return this.data;
    }

    public void setData(List<ThirdEmployeeData> data) {
        this.data = data;
    }
}

