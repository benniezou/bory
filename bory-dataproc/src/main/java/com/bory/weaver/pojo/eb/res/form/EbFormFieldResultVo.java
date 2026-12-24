
package com.bory.weaver.pojo.eb.res.form;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.eb.res.form.vo.FormFieldsResultVo;

public class EbFormFieldResultVo
extends MessageResult {
    private FormFieldsResultVo data;

    public FormFieldsResultVo getData() {
        return this.data;
    }

    public void setData(FormFieldsResultVo data) {
        this.data = data;
    }
}

