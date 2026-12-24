
package com.bory.weaver.pojo.odoc.res;

import java.io.Serializable;
import java.util.List;

public class OdocDataVo
implements Serializable {
    private Integer total;
    private List<OdocData> datas;
    private List<Column> column;

    public Integer getTotal() {
        return this.total;
    }

    public void setTotal(Integer total) {
        this.total = total;
    }

    public List<OdocData> getDatas() {
        return this.datas;
    }

    public void setDatas(List<OdocData> datas) {
        this.datas = datas;
    }

    public List<Column> getColumn() {
        return this.column;
    }

    public void setColumn(List<Column> column) {
        this.column = column;
    }
}

