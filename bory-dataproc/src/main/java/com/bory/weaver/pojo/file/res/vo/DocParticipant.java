
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocParticipant
implements Serializable {
    private String id;
    private String tenantKey;
    private String entityId;
    private String sid;
    private Integer mask;
    private boolean granting;
    private String entryType;
    private String module;
    private String shareType;
    private String name;
    private Avatar avatar;
    private Integer isDefault;
    private boolean canDelete;
    private Integer shareLevel;
    private boolean download;
    private boolean hasSub;
    private boolean deFaultShare;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getEntityId() {
        return this.entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getSid() {
        return this.sid;
    }

    public void setSid(String sid) {
        this.sid = sid;
    }

    public Integer getMask() {
        return this.mask;
    }

    public void setMask(Integer mask) {
        this.mask = mask;
    }

    public boolean isGranting() {
        return this.granting;
    }

    public void setGranting(boolean granting) {
        this.granting = granting;
    }

    public String getEntryType() {
        return this.entryType;
    }

    public void setEntryType(String entryType) {
        this.entryType = entryType;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getShareType() {
        return this.shareType;
    }

    public void setShareType(String shareType) {
        this.shareType = shareType;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Avatar getAvatar() {
        return this.avatar;
    }

    public void setAvatar(Avatar avatar) {
        this.avatar = avatar;
    }

    public Integer getIsDefault() {
        return this.isDefault;
    }

    public void setIsDefault(Integer isDefault) {
        this.isDefault = isDefault;
    }

    public boolean isCanDelete() {
        return this.canDelete;
    }

    public void setCanDelete(boolean canDelete) {
        this.canDelete = canDelete;
    }

    public Integer getShareLevel() {
        return this.shareLevel;
    }

    public void setShareLevel(Integer shareLevel) {
        this.shareLevel = shareLevel;
    }

    public boolean isDownload() {
        return this.download;
    }

    public void setDownload(boolean download) {
        this.download = download;
    }

    public boolean isHasSub() {
        return this.hasSub;
    }

    public void setHasSub(boolean hasSub) {
        this.hasSub = hasSub;
    }

    public boolean isDeFaultShare() {
        return this.deFaultShare;
    }

    public void setDeFaultShare(boolean deFaultShare) {
        this.deFaultShare = deFaultShare;
    }
}

