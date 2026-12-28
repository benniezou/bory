
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;
import java.util.List;

public class BatchResultVo
implements Serializable {
    private List<String> taskIds;
    private List<ResultList> resultList;

    public List<String> getTaskIds() {
        return this.taskIds;
    }

    public void setTaskIds(List<String> taskIds) {
        this.taskIds = taskIds;
    }

    public List<ResultList> getResultList() {
        return this.resultList;
    }

    public void setResultList(List<ResultList> resultList) {
        this.resultList = resultList;
    }
}

