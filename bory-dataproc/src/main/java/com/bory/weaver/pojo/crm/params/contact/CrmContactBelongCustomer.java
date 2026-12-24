
package com.bory.weaver.pojo.crm.params.contact;

import java.io.Serializable;

public class CrmContactBelongCustomer
implements Serializable {
    private Long id;
    private String name;

    public CrmContactBelongCustomer() {
    }

    public CrmContactBelongCustomer(String name) {
        this.name = name;
    }

    public CrmContactBelongCustomer(Long id, String name) {
        this.id = id;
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

