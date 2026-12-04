
package com.bory.weaver.pojo.auth.res;

import com.bory.weaver.pojo.NormalResult;

public class Code
extends NormalResult {
    private String code;

    @Override
    public String getCode() {
        return this.code;
    }

    @Override
    public void setCode(String code) {
        this.code = code;
    }
}

