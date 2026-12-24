
package com.bory.weaver.pojo.eb.res.form;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.eb.res.form.vo.FormAuthDetail;

public class EbFormAuthDetailResultVo
extends MessageResult {
    private FormAuthDetail data;

    public FormAuthDetail getData() {
        return this.data;
    }

    public void setData(FormAuthDetail data) {
        this.data = data;
    }
}

