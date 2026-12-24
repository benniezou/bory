
package com.bory.weaver.pojo.eb.params.table.vo;

import java.io.Serializable;

public class DataJson
implements Serializable {
    private DataJsonData datas;
    private DataJsonHeader header;
    private PageInfo pageInfo;

    public PageInfo getPageInfo() {
        return this.pageInfo;
    }

    public void setPageInfo(PageInfo pageInfo) {
        this.pageInfo = pageInfo;
    }

    public DataJsonData getDatas() {
        return this.datas;
    }

    public void setDatas(DataJsonData datas) {
        this.datas = datas;
    }

    public DataJsonHeader getHeader() {
        return this.header;
    }

    public void setHeader(DataJsonHeader header) {
        this.header = header;
    }
}

