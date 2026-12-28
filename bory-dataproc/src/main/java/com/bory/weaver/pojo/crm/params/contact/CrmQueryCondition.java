
package com.bory.weaver.pojo.crm.params.contact;

import java.io.Serializable;

public class CrmQueryCondition
implements Serializable {
    private String propertyName;
    private String compareType;
    private String propertyValue;

    public CrmQueryCondition() {
    }

    public CrmQueryCondition(String propertyName, String compareType, String propertyValue) {
        this.propertyName = propertyName;
        this.compareType = compareType;
        this.propertyValue = propertyValue;
    }

    public String getCompareType() {
        return this.compareType;
    }

    public void setCompareType(String compareType) {
        this.compareType = compareType;
    }

    public String getPropertyValue() {
        return this.propertyValue;
    }

    public void setPropertyValue(String propertyValue) {
        this.propertyValue = propertyValue;
    }

    public String getPropertyName() {
        return this.propertyName;
    }

    public void setPropertyName(String propertyName) {
        this.propertyName = propertyName;
    }
}

