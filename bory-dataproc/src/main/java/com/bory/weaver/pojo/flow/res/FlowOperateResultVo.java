
package com.bory.weaver.pojo.flow.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.res.vo.FlowOperateCreate;

import java.util.List;

public class FlowOperateResultVo
extends MessageResult {
    private List<FlowOperateCreate> create;
    private List<FlowOperateCreate> update;
    private List<FlowOperateCreate> delete;

    public List<FlowOperateCreate> getUpdate() {
        return this.update;
    }

    public void setUpdate(List<FlowOperateCreate> update) {
        this.update = update;
    }

    public List<FlowOperateCreate> getDelete() {
        return this.delete;
    }

    public void setDelete(List<FlowOperateCreate> delete) {
        this.delete = delete;
    }

    public List<FlowOperateCreate> getCreate() {
        return this.create;
    }

    public void setCreate(List<FlowOperateCreate> create) {
        this.create = create;
    }
}

