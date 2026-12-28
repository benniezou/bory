
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocLogResult;

public class DocLogResultVo
extends MessageResult {
    private DocLogResult data;

    public DocLogResult getData() {
        return this.data;
    }

    public void setData(DocLogResult data) {
        this.data = data;
    }
}

