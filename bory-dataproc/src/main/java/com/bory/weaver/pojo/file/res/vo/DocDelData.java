
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;
import java.util.List;

public class DocDelData
implements Serializable {
    private String docDelCode;
    private List<Long> ids;

    public String getDocDelCode() {
        return this.docDelCode;
    }

    public void setDocDelCode(String docDelCode) {
        this.docDelCode = docDelCode;
    }

    public List<Long> getIds() {
        return this.ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }
}

