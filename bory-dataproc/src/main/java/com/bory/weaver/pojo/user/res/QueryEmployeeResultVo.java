
package com.bory.weaver.pojo.user.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.user.res.vo.QueryEmployeeData;

public class QueryEmployeeResultVo
extends MessageResult {
    private QueryEmployeeData data;

    public QueryEmployeeData getData() {
        return this.data;
    }

    public void setData(QueryEmployeeData data) {
        this.data = data;
    }
}

