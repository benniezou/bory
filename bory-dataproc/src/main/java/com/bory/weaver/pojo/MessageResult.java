
package com.bory.weaver.pojo;

import java.io.Serializable;

public class MessageResult
implements Serializable {
    private NormalResult message;

    public NormalResult getMessage() {
        return this.message;
    }

    public void setMessage(NormalResult message) {
        this.message = message;
    }
}

