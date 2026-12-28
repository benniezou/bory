
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.DocumentListData;

public class DocumentListResultVo
extends MessageResult {
    private DocumentListData data;

    public DocumentListData getData() {
        return this.data;
    }

    public void setData(DocumentListData data) {
        this.data = data;
    }
}

