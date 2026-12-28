
package com.bory.weaver.pojo.crm.params.clue;

import java.io.Serializable;

public class ClueSource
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

    public ClueSource(String name, String id) {
        this.name = name;
        this.id = id;
    }

    public ClueSource(String name) {
        this.name = name;
    }

    public ClueSource() {
    }
}

