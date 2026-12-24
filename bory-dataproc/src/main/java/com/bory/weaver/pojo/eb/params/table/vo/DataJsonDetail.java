
package com.bory.weaver.pojo.eb.params.table.vo;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class DataJsonDetail
implements Serializable {
    private Operate operate;
    private List<Map<String, String>> datas;

    public Operate getOperate() {
        return this.operate;
    }

    public void setOperate(Operate operate) {
        this.operate = operate;
    }

    public List<Map<String, String>> getDatas() {
        return this.datas;
    }

    public void setDatas(List<Map<String, String>> datas) {
        this.datas = datas;
    }
}

