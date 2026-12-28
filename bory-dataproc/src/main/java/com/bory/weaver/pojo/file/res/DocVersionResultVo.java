
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocVersionData;

public class DocVersionResultVo
extends MessageResult {
    private DocVersionData data;

    public DocVersionData getData() {
        return this.data;
    }

    public void setData(DocVersionData data) {
        this.data = data;
    }
}

