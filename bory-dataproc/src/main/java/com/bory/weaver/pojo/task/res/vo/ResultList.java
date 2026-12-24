
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;

public class ResultList
implements Serializable {
    private String id;
    private String name;
    private String status;
    private TaskResultListVo data;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public TaskResultListVo getData() {
        return this.data;
    }

    public void setData(TaskResultListVo data) {
        this.data = data;
    }
}

