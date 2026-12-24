
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocData;

public class DocResultVo
extends MessageResult {
    private DocData data;

    public DocData getData() {
        return this.data;
    }

    public void setData(DocData data) {
        this.data = data;
    }
}

