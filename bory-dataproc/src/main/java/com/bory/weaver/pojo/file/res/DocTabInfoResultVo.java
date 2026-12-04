
package com.bory.weaver.pojo.file.res;

import com.bory.weaver.pojo.MessageResult;

import java.util.List;

public class DocTabInfoResultVo
extends MessageResult {
    private List<String> data;

    public List<String> getData() {
        return this.data;
    }

    public void setData(List<String> data) {
        this.data = data;
    }
}

