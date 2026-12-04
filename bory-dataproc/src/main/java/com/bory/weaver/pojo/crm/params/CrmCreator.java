
package com.bory.weaver.pojo.crm.params;

import java.io.Serializable;

public class CrmCreator
implements Serializable {
    private String name;
    private Long id;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}

