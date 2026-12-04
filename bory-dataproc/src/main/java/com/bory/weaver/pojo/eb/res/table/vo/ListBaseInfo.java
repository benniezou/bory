
package com.bory.weaver.pojo.eb.res.table.vo;

import java.io.Serializable;

public class ListBaseInfo
implements Serializable {
    private String id;
    private String name;
    private Integer openChildList;
    private Integer isShowFollow;
    private Integer isNoPermissionList;
    private Integer setTop;
    private Integer readState;
    private boolean enableGroup;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getOpenChildList() {
        return this.openChildList;
    }

    public void setOpenChildList(Integer openChildList) {
        this.openChildList = openChildList;
    }

    public Integer getIsShowFollow() {
        return this.isShowFollow;
    }

    public void setIsShowFollow(Integer isShowFollow) {
        this.isShowFollow = isShowFollow;
    }

    public Integer getIsNoPermissionList() {
        return this.isNoPermissionList;
    }

    public void setIsNoPermissionList(Integer isNoPermissionList) {
        this.isNoPermissionList = isNoPermissionList;
    }

    public Integer getSetTop() {
        return this.setTop;
    }

    public void setSetTop(Integer setTop) {
        this.setTop = setTop;
    }

    public Integer getReadState() {
        return this.readState;
    }

    public void setReadState(Integer readState) {
        this.readState = readState;
    }

    public boolean isEnableGroup() {
        return this.enableGroup;
    }

    public void setEnableGroup(boolean enableGroup) {
        this.enableGroup = enableGroup;
    }
}

