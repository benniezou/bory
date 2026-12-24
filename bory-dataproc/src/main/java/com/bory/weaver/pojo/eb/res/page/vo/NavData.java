
package com.bory.weaver.pojo.eb.res.page.vo;

import java.io.Serializable;

public class NavData
implements Serializable {
    private String id;
    private String name;
    private String pid;
    private Page page;
    private String openMode;
    private boolean isHomePage;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPid() {
        return this.pid;
    }

    public void setPid(String pid) {
        this.pid = pid;
    }

    public Page getPage() {
        return this.page;
    }

    public void setPage(Page page) {
        this.page = page;
    }

    public String getOpenMode() {
        return this.openMode;
    }

    public void setOpenMode(String openMode) {
        this.openMode = openMode;
    }

    public boolean isHomePage() {
        return this.isHomePage;
    }

    public void setHomePage(boolean homePage) {
        this.isHomePage = homePage;
    }
}

