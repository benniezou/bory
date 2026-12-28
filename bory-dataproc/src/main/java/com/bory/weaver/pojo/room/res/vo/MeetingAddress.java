
package com.bory.weaver.pojo.room.res.vo;

import java.io.Serializable;

public class MeetingAddress
implements Serializable {
    private String address;
    private Long id;

    public String getAddress() {
        return this.address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}

