
package com.bory.weaver.pojo.calendar.res.vo;

import java.io.Serializable;

public class Avatar
implements Serializable {
    private String id;
    private String p5;
    private String previewPath;
    private String appPreviewPath;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getP5() {
        return this.p5;
    }

    public void setP5(String p5) {
        this.p5 = p5;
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

