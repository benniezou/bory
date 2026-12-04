
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocList;

public class DocListResultVo
extends MessageResult {
    private DocList data;

    public DocList getData() {
        return this.data;
    }

    public void setData(DocList data) {
        this.data = data;
    }
}

