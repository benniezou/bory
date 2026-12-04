
package com.bory.weaver.pojo.calendar.params.vo;

import java.io.Serializable;
import java.util.List;

public class CalendarSignConfig
implements Serializable {
    private List<Addr> addrs;
    private String signRange;
    private String clientLimit;
    private String qrCodePermission;

    public List<Addr> getAddrs() {
        return this.addrs;
    }

    public void setAddrs(List<Addr> addrs) {
        this.addrs = addrs;
    }

    public String getSignRange() {
        return this.signRange;
    }

    public void setSignRange(String signRange) {
        this.signRange = signRange;
    }

    public String getClientLimit() {
        return this.clientLimit;
    }

    public void setClientLimit(String clientLimit) {
        this.clientLimit = clientLimit;
    }

    public String getQrCodePermission() {
        return this.qrCodePermission;
    }

    public void setQrCodePermission(String qrCodePermission) {
        this.qrCodePermission = qrCodePermission;
    }
}

