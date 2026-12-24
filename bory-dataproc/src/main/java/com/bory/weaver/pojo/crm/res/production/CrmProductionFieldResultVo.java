
package com.bory.weaver.pojo.crm.res.production;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.res.production.vo.ProductionFormField;

import java.util.List;

public class CrmProductionFieldResultVo
extends MessageResult {
    private List<ProductionFormField> data;

    public List<ProductionFormField> getData() {
        return this.data;
    }

    public void setData(List<ProductionFormField> data) {
        this.data = data;
    }
}

