
package com.bory.weaver.pojo.crm.res.clue;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.params.clue.CrmClueIndustry;

import java.util.List;

public class CrmMangeClueResultVo
extends MessageResult {
    private List<CrmClueIndustry> data;

    public List<CrmClueIndustry> getData() {
        return this.data;
    }

    public void setData(List<CrmClueIndustry> data) {
        this.data = data;
    }
}

