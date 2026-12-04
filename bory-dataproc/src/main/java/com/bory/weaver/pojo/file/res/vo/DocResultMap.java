
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocResultMap
implements Serializable {
    private boolean currentUserFlag;
    private String checked;

    public boolean isCurrentUserFlag() {
        return this.currentUserFlag;
    }

    public void setCurrentUserFlag(boolean currentUserFlag) {
        this.currentUserFlag = currentUserFlag;
    }

    public String getChecked() {
        return this.checked;
    }

    public void setChecked(String checked) {
        this.checked = checked;
    }
}

