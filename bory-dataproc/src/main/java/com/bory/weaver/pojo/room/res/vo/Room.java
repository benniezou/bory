
package com.bory.weaver.pojo.room.res.vo;

import java.io.Serializable;

public class Room
implements Serializable {
    private String name;
    private String place;
    private Integer galleryful;
    private boolean projector;
    private String remarks;
    private boolean locked;
    private String createTime;
    private String lastUpdateTime;
    private RoomCreator creater;
    private String module;
    private boolean delete;
    private String id;
    private Integer allowMaxnum;
    private Long creator;
    private Integer deleteType;
    private Integer dsporder;
    private String myBuilding;
    private String tenantKey;
    private String updateTime;
    private Integer status;

    public Integer getStatus() {
        return this.status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getAllowMaxnum() {
        return this.allowMaxnum;
    }

    public void setAllowMaxnum(Integer allowMaxnum) {
        this.allowMaxnum = allowMaxnum;
    }

    public Long getCreator() {
        return this.creator;
    }

    public void setCreator(Long creator) {
        this.creator = creator;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public Integer getDsporder() {
        return this.dsporder;
    }

    public void setDsporder(Integer dsporder) {
        this.dsporder = dsporder;
    }

    public String getMyBuilding() {
        return this.myBuilding;
    }

    public void setMyBuilding(String myBuilding) {
        this.myBuilding = myBuilding;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPlace() {
        return this.place;
    }

    public void setPlace(String place) {
        this.place = place;
    }

    public Integer getGalleryful() {
        return this.galleryful;
    }

    public void setGalleryful(Integer galleryful) {
        this.galleryful = galleryful;
    }

    public boolean isProjector() {
        return this.projector;
    }

    public void setProjector(boolean projector) {
        this.projector = projector;
    }

    public String getRemarks() {
        return this.remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getLastUpdateTime() {
        return this.lastUpdateTime;
    }

    public void setLastUpdateTime(String lastUpdateTime) {
        this.lastUpdateTime = lastUpdateTime;
    }

    public RoomCreator getCreater() {
        return this.creater;
    }

    public void setCreater(RoomCreator creater) {
        this.creater = creater;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }
}

