
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;
import java.util.List;

public class TaskResultListVo
implements Serializable {
    private CurrentStatus currentStatus;
    private List<ChangeableStatusList> changeableStatusList;

    public CurrentStatus getCurrentStatus() {
        return this.currentStatus;
    }

    public void setCurrentStatus(CurrentStatus currentStatus) {
        this.currentStatus = currentStatus;
    }

    public List<ChangeableStatusList> getChangeableStatusList() {
        return this.changeableStatusList;
    }

    public void setChangeableStatusList(List<ChangeableStatusList> changeableStatusList) {
        this.changeableStatusList = changeableStatusList;
    }
}

