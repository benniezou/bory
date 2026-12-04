
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocNodeData;

public class DocNodeResultVo
extends MessageResult {
    private DocNodeData data;

    public DocNodeData getData() {
        return this.data;
    }

    public void setData(DocNodeData data) {
        this.data = data;
    }
}

