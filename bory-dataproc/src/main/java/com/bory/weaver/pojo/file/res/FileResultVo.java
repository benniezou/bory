
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.res.vo.FileInfo;

public class FileResultVo
extends MessageResult {
    private FileInfo data;

    public FileInfo getData() {
        return this.data;
    }

    public void setData(FileInfo data) {
        this.data = data;
    }
}

