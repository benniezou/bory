
package com.bory.weaver.pojo.file.params;

import java.io.Serializable;

public class DocFolder
implements Serializable {
    private String id;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public DocFolder() {
    }

    public DocFolder(String id) {
        this.id = id;
    }
}

