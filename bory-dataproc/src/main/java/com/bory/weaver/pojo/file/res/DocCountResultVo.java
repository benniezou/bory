
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocCount;

public class DocCountResultVo
extends MessageResult {
    private DocCount data;

    public DocCount getData() {
        return this.data;
    }

    public void setData(DocCount data) {
        this.data = data;
    }
}

