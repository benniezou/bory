
package com.bory.weaver.pojo.flow.params;

import java.io.Serializable;
import java.util.List;

public class UnOperatorParam
implements Serializable {
    private boolean needUnOperators;
    private boolean needAllUnOperators;
    private List<String> typeList;

    public boolean isNeedUnOperators() {
        return this.needUnOperators;
    }

    public void setNeedUnOperators(boolean needUnOperators) {
        this.needUnOperators = needUnOperators;
    }

    public boolean isNeedAllUnOperators() {
        return this.needAllUnOperators;
    }

    public void setNeedAllUnOperators(boolean needAllUnOperators) {
        this.needAllUnOperators = needAllUnOperators;
    }

    public List<String> getTypeList() {
        return this.typeList;
    }

    public void setTypeList(List<String> typeList) {
        this.typeList = typeList;
    }
}

