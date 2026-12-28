
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class CheckVO
implements Serializable {
    private String checkTime;
    private String checkAddress;

    public String getCheckTime() {
        return this.checkTime;
    }

    public void setCheckTime(String checkTime) {
        this.checkTime = checkTime;
    }

    public String getCheckAddress() {
        return this.checkAddress;
    }

    public void setCheckAddress(String checkAddress) {
        this.checkAddress = checkAddress;
    }
}

