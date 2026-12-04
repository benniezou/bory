
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;

public class FormData
implements Serializable {
    private boolean delete;
    private Long id;

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}

