
package com.bory.weaver.pojo.crm.res.sale;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.res.sale.vo.CrmSaleResultData;

public class CrmSaleResultVo
extends MessageResult {
    private CrmSaleResultData data;

    public CrmSaleResultData getData() {
        return this.data;
    }

    public void setData(CrmSaleResultData data) {
        this.data = data;
    }
}

