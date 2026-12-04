
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocSaveData;

public class DocSaveResultVo
extends MessageResult {
    private DocSaveData data;

    public DocSaveData getData() {
        return this.data;
    }

    public void setData(DocSaveData data) {
        this.data = data;
    }
}

