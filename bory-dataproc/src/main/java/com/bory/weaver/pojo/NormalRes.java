
package com.bory.weaver.pojo;

public class NormalRes<T>
extends MessageResult {
    private T data;

    public T getData() {
        return this.data;
    }

    public void setData(T data) {
        this.data = data;
    }
}

