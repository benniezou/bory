
package com.bory.weaver.pojo.eb.params.form;

import com.bory.weaver.pojo.eb.params.EbVo;
import com.bory.weaver.pojo.eb.params.table.vo.DataJson;

public class EbFormVo
extends EbVo {
    private DataJson dataJson;
    private Long objId;
    private String isReturnDetail;
    private Long dataId;

    public DataJson getDataJson() {
        return this.dataJson;
    }

    public void setDataJson(DataJson dataJson) {
        this.dataJson = dataJson;
    }

    public Long getObjId() {
        return this.objId;
    }

    public void setObjId(Long objId) {
        this.objId = objId;
    }

    public String getIsReturnDetail() {
        return this.isReturnDetail;
    }

    public void setIsReturnDetail(String isReturnDetail) {
        this.isReturnDetail = isReturnDetail;
    }

    public Long getDataId() {
        return this.dataId;
    }

    public void setDataId(Long dataId) {
        this.dataId = dataId;
    }
}

