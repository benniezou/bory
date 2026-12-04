
package com.bory.weaver.pojo.task.params.vo;

import java.io.Serializable;
import java.util.List;

public class EntityRemind
implements Serializable {
    private Integer time;
    private String type;
    private List<String> remindEntryList;

    public Integer getTime() {
        return this.time;
    }

    public void setTime(Integer time) {
        this.time = time;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public List<String> getRemindEntryList() {
        return this.remindEntryList;
    }

    public void setRemindEntryList(List<String> remindEntryList) {
        this.remindEntryList = remindEntryList;
    }
}

