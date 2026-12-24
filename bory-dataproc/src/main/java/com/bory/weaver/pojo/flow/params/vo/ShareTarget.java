
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;
import java.util.List;

public class ShareTarget
implements Serializable {
    private String shareType;
    private String shareObjId;
    private List<Integer> permissionTypeList;
    private List<Integer> shareCheckBoxList;
    private String minSeclevel;
    private String maxSeclevel;
    private String shareTragetType;
    private String targetStationBsId;

    public String getShareType() {
        return this.shareType;
    }

    public void setShareType(String shareType) {
        this.shareType = shareType;
    }

    public String getShareObjId() {
        return this.shareObjId;
    }

    public void setShareObjId(String shareObjId) {
        this.shareObjId = shareObjId;
    }

    public List<Integer> getPermissionTypeList() {
        return this.permissionTypeList;
    }

    public void setPermissionTypeList(List<Integer> permissionTypeList) {
        this.permissionTypeList = permissionTypeList;
    }

    public List<Integer> getShareCheckBoxList() {
        return this.shareCheckBoxList;
    }

    public void setShareCheckBoxList(List<Integer> shareCheckBoxList) {
        this.shareCheckBoxList = shareCheckBoxList;
    }

    public String getMinSeclevel() {
        return this.minSeclevel;
    }

    public void setMinSeclevel(String minSeclevel) {
        this.minSeclevel = minSeclevel;
    }

    public String getMaxSeclevel() {
        return this.maxSeclevel;
    }

    public void setMaxSeclevel(String maxSeclevel) {
        this.maxSeclevel = maxSeclevel;
    }

    public String getShareTragetType() {
        return this.shareTragetType;
    }

    public void setShareTragetType(String shareTragetType) {
        this.shareTragetType = shareTragetType;
    }

    public String getTargetStationBsId() {
        return this.targetStationBsId;
    }

    public void setTargetStationBsId(String targetStationBsId) {
        this.targetStationBsId = targetStationBsId;
    }
}

