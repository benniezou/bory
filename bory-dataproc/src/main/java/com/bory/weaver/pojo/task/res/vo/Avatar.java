
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;

public class Avatar
implements Serializable {
    private String appDownloadUrl;
    private String appPreviewPath;
    private String appPreviewUrl;
    private String downloadUrl;
    private String id;
    private String p3;
    private String p5;
    private String previewPath;
    private String previewUrl;
    private String url;

    public String getAppDownloadUrl() {
        return this.appDownloadUrl;
    }

    public void setAppDownloadUrl(String appDownloadUrl) {
        this.appDownloadUrl = appDownloadUrl;
    }

    public String getAppPreviewPath() {
        return this.appPreviewPath;
    }

    public void setAppPreviewPath(String appPreviewPath) {
        this.appPreviewPath = appPreviewPath;
    }

    public String getAppPreviewUrl() {
        return this.appPreviewUrl;
    }

    public void setAppPreviewUrl(String appPreviewUrl) {
        this.appPreviewUrl = appPreviewUrl;
    }

    public String getDownloadUrl() {
        return this.downloadUrl;
    }

    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }

    public String getPreviewPath() {
        return this.previewPath;
    }

    public void setPreviewPath(String previewPath) {
        this.previewPath = previewPath;
    }

    public String getPreviewUrl() {
        return this.previewUrl;
    }

    public void setPreviewUrl(String previewUrl) {
        this.previewUrl = previewUrl;
    }

    public String getUrl() {
        return this.url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getP3() {
        return this.p3;
    }

    public void setP3(String p3) {
        this.p3 = p3;
    }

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
}

