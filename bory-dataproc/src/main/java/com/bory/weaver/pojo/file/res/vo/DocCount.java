
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocCount
implements Serializable {
    private Integer count;
    private boolean enableFullSearch;
    private boolean invokeFullsearch;
    private boolean fromFullSearch;

    public boolean isEnableFullSearch() {
        return this.enableFullSearch;
    }

    public void setEnableFullSearch(boolean enableFullSearch) {
        this.enableFullSearch = enableFullSearch;
    }

    public boolean isInvokeFullsearch() {
        return this.invokeFullsearch;
    }

    public void setInvokeFullsearch(boolean invokeFullsearch) {
        this.invokeFullsearch = invokeFullsearch;
    }

    public boolean isFromFullSearch() {
        return this.fromFullSearch;
    }

    public void setFromFullSearch(boolean fromFullSearch) {
        this.fromFullSearch = fromFullSearch;
    }

    public Integer getCount() {
        return this.count;
    }

    public void setCount(Integer count) {
        this.count = count;
    }
}

