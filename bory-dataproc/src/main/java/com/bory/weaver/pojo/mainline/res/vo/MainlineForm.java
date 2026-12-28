
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;

public class MainlineForm
implements Serializable {
    private String createTime;
    private String name;
    private Long id;
    private FormOperator operator;

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public FormOperator getOperator() {
        return this.operator;
    }

    public void setOperator(FormOperator operator) {
        this.operator = operator;
    }
}

