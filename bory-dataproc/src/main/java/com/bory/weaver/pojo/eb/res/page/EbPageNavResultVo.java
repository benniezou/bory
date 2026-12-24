
package com.bory.weaver.pojo.eb.res.page;

import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.eb.res.page.vo.NavData;

public class EbPageNavResultVo
extends NormalResult {
    private boolean status;
    private NavData data;
    private boolean fail;

    public boolean isFail() {
        return this.fail;
    }

    public void setFail(boolean fail) {
        this.fail = fail;
    }

    public boolean isStatus() {
        return this.status;
    }

    public void setStatus(boolean status) {
        this.status = status;
    }

    public NavData getData() {
        return this.data;
    }

    public void setData(NavData data) {
        this.data = data;
    }
}

