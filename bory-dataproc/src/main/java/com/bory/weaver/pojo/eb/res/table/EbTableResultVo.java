
package com.bory.weaver.pojo.eb.res.table;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.eb.res.table.vo.TableDataVo;

public class EbTableResultVo
extends MessageResult {
    private TableDataVo data;

    public TableDataVo getData() {
        return this.data;
    }

    public void setData(TableDataVo data) {
        this.data = data;
    }
}

