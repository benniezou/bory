
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;
import java.util.List;

public class DocList
implements Serializable {
    private List<DocData> docList;

    public List<DocData> getDocList() {
        return this.docList;
    }

    public void setDocList(List<DocData> docList) {
        this.docList = docList;
    }
}

