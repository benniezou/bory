
package com.bory.weaver.pojo.eb.params.table;

import com.bory.weaver.pojo.eb.params.EbVo;
import com.bory.weaver.pojo.eb.params.table.vo.DataJson;

public class EbTableVo
extends EbVo {
    private Long listId;
    private DataJson dataJson;

    public Long getListId() {
        return this.listId;
    }

    public void setListId(Long listId) {
        this.listId = listId;
    }

    public DataJson getDataJson() {
        return this.dataJson;
    }

    public void setDataJson(DataJson dataJson) {
        this.dataJson = dataJson;
    }
}

