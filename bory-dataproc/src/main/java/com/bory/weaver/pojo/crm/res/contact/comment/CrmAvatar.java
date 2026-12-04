
package com.bory.weaver.pojo.crm.res.contact.comment;

import java.io.Serializable;

public class CrmAvatar
implements Serializable {
    private String name;
    private String previewPath;
    private String appPreviewPath;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPreviewPath() {
        return this.previewPath;
    }

    public void setPreviewPath(String previewPath) {
        this.previewPath = previewPath;
    }

    public String getAppPreviewPath() {
        return this.appPreviewPath;
    }

    public void setAppPreviewPath(String appPreviewPath) {
        this.appPreviewPath = appPreviewPath;
    }
}

