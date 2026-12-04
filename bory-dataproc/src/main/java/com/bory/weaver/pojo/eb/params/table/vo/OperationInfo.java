
package com.bory.weaver.pojo.eb.params.table.vo;

import java.io.Serializable;

public class OperationInfo
implements Serializable {
    private String checkRight;
    private String doAction;
    private String optionNoFindIgnore;

    public String getOptionNoFindIgnore() {
        return this.optionNoFindIgnore;
    }

    public void setOptionNoFindIgnore(String optionNoFindIgnore) {
        this.optionNoFindIgnore = optionNoFindIgnore;
    }

    public String getDoAction() {
        return this.doAction;
    }

    public void setDoAction(String doAction) {
        this.doAction = doAction;
    }

    public String getCheckRight() {
        return this.checkRight;
    }

    public void setCheckRight(String checkRight) {
        this.checkRight = checkRight;
    }
}

