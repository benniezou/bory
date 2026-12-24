
package com.bory.weaver.pojo.crm.res.production;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.res.production.vo.ProductionCustomForm;

import java.util.List;

public class CrmProductionFormResultVo
extends MessageResult {
    private List<ProductionCustomForm> data;

    public List<ProductionCustomForm> getData() {
        return this.data;
    }

    public void setData(List<ProductionCustomForm> data) {
        this.data = data;
    }
}

