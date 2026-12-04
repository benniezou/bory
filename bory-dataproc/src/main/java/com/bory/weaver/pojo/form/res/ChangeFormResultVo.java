
package com.bory.weaver.pojo.form.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.form.res.vo.Form;

import java.util.List;

public class ChangeFormResultVo
extends MessageResult {
    private List<Form> delList;
    private List<Form> updateList;
    private List<Form> addList;

    public List<Form> getDelList() {
        return this.delList;
    }

    public void setDelList(List<Form> delList) {
        this.delList = delList;
    }

    public List<Form> getUpdateList() {
        return this.updateList;
    }

    public void setUpdateList(List<Form> updateList) {
        this.updateList = updateList;
    }

    public List<Form> getAddList() {
        return this.addList;
    }

    public void setAddList(List<Form> addList) {
        this.addList = addList;
    }
}

