
package com.bory.weaver.pojo.blog.res;

import java.io.Serializable;

public class BlogStatus
implements Serializable {
    private String status;
    private String date;

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }
}

