
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;

public class UserOutFormData
implements Serializable {
    private UserFormData formData;

    public UserFormData getFormData() {
        return this.formData;
    }

    public void setFormData(UserFormData formData) {
        this.formData = formData;
    }
}

