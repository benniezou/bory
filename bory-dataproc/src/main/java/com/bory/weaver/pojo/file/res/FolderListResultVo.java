
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.FolderData;

import java.util.List;

public class FolderListResultVo
extends MessageResult {
    private List<FolderData> data;

    public List<FolderData> getData() {
        return this.data;
    }

    public void setData(List<FolderData> data) {
        this.data = data;
    }
}

