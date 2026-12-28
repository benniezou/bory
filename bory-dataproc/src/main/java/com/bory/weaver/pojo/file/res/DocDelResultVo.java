
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocDelData;

import java.util.List;

public class DocDelResultVo
extends MessageResult {
    private List<DocDelData> data;

    public List<DocDelData> getData() {
        return this.data;
    }

    public void setData(List<DocDelData> data) {
        this.data = data;
    }
}

