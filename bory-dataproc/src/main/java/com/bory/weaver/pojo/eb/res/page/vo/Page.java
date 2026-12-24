
package com.bory.weaver.pojo.eb.res.page.vo;

import java.io.Serializable;

public class Page
implements Serializable {
    private String pageId;
    private String pageName;
    private String pageType;

    public String getPageId() {
        return this.pageId;
    }

    public void setPageId(String pageId) {
        this.pageId = pageId;
    }

    public String getPageName() {
        return this.pageName;
    }

    public void setPageName(String pageName) {
        this.pageName = pageName;
    }

    public String getPageType() {
        return this.pageType;
    }

    public void setPageType(String pageType) {
        this.pageType = pageType;
    }
}

