
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;
import java.util.List;

public class BatchOpResultVo
implements Serializable {
    private List<ResultList> resultList;

    public List<ResultList> getResultList() {
        return this.resultList;
    }

    public void setResultList(List<ResultList> resultList) {
        this.resultList = resultList;
    }
}

