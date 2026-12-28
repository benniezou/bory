
package com.bory.weaver.pojo.crm.params.clue;

import java.io.Serializable;

public class ClueFollowStatus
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

    public ClueFollowStatus(String name) {
        this.name = name;
    }

    public ClueFollowStatus(String name, String id) {
        this.name = name;
        this.id = id;
    }

    public ClueFollowStatus() {
    }
}

