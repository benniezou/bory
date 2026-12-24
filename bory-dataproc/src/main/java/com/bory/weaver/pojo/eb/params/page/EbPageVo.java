
package com.bory.weaver.pojo.eb.params.page;

import com.bory.weaver.pojo.eb.params.EbVo;

public class EbPageVo
extends EbVo {
    private Long pageId;
    private String compId;

    public Long getPageId() {
        return this.pageId;
    }

    public void setPageId(Long pageId) {
        this.pageId = pageId;
    }

    public String getCompId() {
        return this.compId;
    }

    public void setCompId(String compId) {
        this.compId = compId;
    }
}

