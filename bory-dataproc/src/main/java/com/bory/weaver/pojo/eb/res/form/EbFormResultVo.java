
package com.bory.weaver.pojo.eb.res.form;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.eb.res.table.vo.TableDataCount;

public class EbFormResultVo
extends MessageResult {
    private TableDataCount data;

    public TableDataCount getData() {
        return this.data;
    }

    public void setData(TableDataCount data) {
        this.data = data;
    }
}

