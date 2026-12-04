
package com.bory.weaver.pojo.file.params;

import java.io.Serializable;

public class DocOrder
implements Serializable {
    private String property;
    private String direction;

    public String getProperty() {
        return this.property;
    }

    public void setProperty(String property) {
        this.property = property;
    }

    public String getDirection() {
        return this.direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    public DocOrder() {
    }

    public DocOrder(String property, String direction) {
        this.property = property;
        this.direction = direction;
    }
}

