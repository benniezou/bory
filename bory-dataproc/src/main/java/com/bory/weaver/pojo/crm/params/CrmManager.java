
package com.bory.weaver.pojo.crm.params;

import java.io.Serializable;

public class CrmManager
implements Serializable {
    private Long id;
    private String name;

    public CrmManager() {
    }

    public CrmManager(Long id, String name) {
        this.id = id;
        this.name = name;
    }

    public CrmManager(String name) {
        this.name = name;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

