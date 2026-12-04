
package com.bory.weaver.pojo.form.res.vo;

import java.io.Serializable;

public class FormReporter
implements Serializable {
    private Long id;
    private String userid;
    private String username;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUserid() {
        return this.userid;
    }

    public void setUserid(String userid) {
        this.userid = userid;
    }

    public String getUsername() {
        return this.username;
    }

    public void setUsername(String username) {
        this.username = username;
    }
}

