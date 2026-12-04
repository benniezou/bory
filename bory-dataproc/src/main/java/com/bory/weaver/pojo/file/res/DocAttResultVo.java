
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocAttData;

import java.util.List;

public class DocAttResultVo
extends MessageResult {
    private List<DocAttData> data;

    public List<DocAttData> getData() {
        return this.data;
    }

    public void setData(List<DocAttData> data) {
        this.data = data;
    }
}

