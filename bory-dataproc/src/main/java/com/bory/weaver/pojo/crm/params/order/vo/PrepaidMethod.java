
package com.bory.weaver.pojo.crm.params.order.vo;

import java.io.Serializable;

public class PrepaidMethod
implements Serializable {
    private String name;

    public PrepaidMethod() {
    }

    public PrepaidMethod(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

