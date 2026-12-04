
package com.bory.weaver.pojo.eb.params.table.vo;

import java.io.Serializable;
import java.util.Map;

public class DataJsonData
implements Serializable {
    private Map<String, String> mainTable;
    private OperationInfo operationinfo;
    private DataJsonDetail detail1;

    public Map<String, String> getMainTable() {
        return this.mainTable;
    }

    public void setMainTable(Map<String, String> mainTable) {
        this.mainTable = mainTable;
    }

    public OperationInfo getOperationinfo() {
        return this.operationinfo;
    }

    public void setOperationinfo(OperationInfo operationinfo) {
        this.operationinfo = operationinfo;
    }

    public DataJsonDetail getDetail1() {
        return this.detail1;
    }

    public void setDetail1(DataJsonDetail detail1) {
        this.detail1 = detail1;
    }
}

