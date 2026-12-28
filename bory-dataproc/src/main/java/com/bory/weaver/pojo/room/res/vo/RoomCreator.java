
package com.bory.weaver.pojo.room.res.vo;

import java.io.Serializable;

public class RoomCreator
implements Serializable {
    private String name;
    private String id;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }
}

