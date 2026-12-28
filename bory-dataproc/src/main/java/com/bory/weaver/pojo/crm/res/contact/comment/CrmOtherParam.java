
package com.bory.weaver.pojo.crm.res.contact.comment;

import java.io.Serializable;
import java.util.Map;

public class CrmOtherParam
implements Serializable {
    private Map<String, Object> otherParam;

    public Map<String, Object> getOtherParam() {
        return this.otherParam;
    }

    public void setOtherParam(Map<String, Object> otherParam) {
        this.otherParam = otherParam;
    }
}

