
package com.bory.weaver.pojo.eb.params.table.vo;

import java.io.Serializable;

public class DataJsonHeader
implements Serializable {
    private String isReturnDetail;
    private Long objId;
    private String checkRight;
    private String recordCount;

    public String getCheckRight() {
        return this.checkRight;
    }

    public void setCheckRight(String checkRight) {
        this.checkRight = checkRight;
    }

    public String getRecordCount() {
        return this.recordCount;
    }

    public void setRecordCount(String recordCount) {
        this.recordCount = recordCount;
    }

    public String getIsReturnDetail() {
        return this.isReturnDetail;
    }

    public void setIsReturnDetail(String isReturnDetail) {
        this.isReturnDetail = isReturnDetail;
    }

    public Long getObjId() {
        return this.objId;
    }

    public void setObjId(Long objId) {
        this.objId = objId;
    }
}

