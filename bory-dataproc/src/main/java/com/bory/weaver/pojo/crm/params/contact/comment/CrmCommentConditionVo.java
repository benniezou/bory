
package com.bory.weaver.pojo.crm.params.contact.comment;

import java.io.Serializable;
import java.util.List;

public class CrmCommentConditionVo
implements Serializable {
    private List<CrmCommentCondition> conditions;
    private String orderBy;
    private String orderWay;

    public List<CrmCommentCondition> getConditions() {
        return this.conditions;
    }

    public void setConditions(List<CrmCommentCondition> conditions) {
        this.conditions = conditions;
    }

    public String getOrderBy() {
        return this.orderBy;
    }

    public void setOrderBy(String orderBy) {
        this.orderBy = orderBy;
    }

    public String getOrderWay() {
        return this.orderWay;
    }

    public void setOrderWay(String orderWay) {
        this.orderWay = orderWay;
    }
}

