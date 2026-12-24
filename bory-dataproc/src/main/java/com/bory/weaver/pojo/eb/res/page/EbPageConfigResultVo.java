
package com.bory.weaver.pojo.eb.res.page;

import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.eb.res.page.vo.ComConfig;

public class EbPageConfigResultVo
extends NormalResult {
    private boolean status;
    private boolean fail;
    private ComConfig data;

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

    public ComConfig getData() {
        return this.data;
    }

    public void setData(ComConfig data) {
        this.data = data;
    }
}

