
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocFile
implements Serializable {
    private String id;
    private String refId;
    private String name;
    private String fileid;
    private String type;
    private Integer size;
    private String description;
    private Long uploadTime;
    private String module;
    private String encryptId;
    private String signTip;
    private boolean ban;
    private String extName;
    private boolean doc;
    private boolean img;
    private String docId;
    private String docType;
    private boolean image;
    private boolean hasRef;
    private boolean qysFile;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRefId() {
        return this.refId;
    }

    public void setRefId(String refId) {
        this.refId = refId;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFileid() {
        return this.fileid;
    }

    public void setFileid(String fileid) {
        this.fileid = fileid;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getSize() {
        return this.size;
    }

    public void setSize(Integer size) {
        this.size = size;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getUploadTime() {
        return this.uploadTime;
    }

    public void setUploadTime(Long uploadTime) {
        this.uploadTime = uploadTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getEncryptId() {
        return this.encryptId;
    }

    public void setEncryptId(String encryptId) {
        this.encryptId = encryptId;
    }

    public String getSignTip() {
        return this.signTip;
    }

    public void setSignTip(String signTip) {
        this.signTip = signTip;
    }

    public boolean isBan() {
        return this.ban;
    }

    public void setBan(boolean ban) {
        this.ban = ban;
    }

    public String getExtName() {
        return this.extName;
    }

    public void setExtName(String extName) {
        this.extName = extName;
    }

    public boolean isDoc() {
        return this.doc;
    }

    public void setDoc(boolean doc) {
        this.doc = doc;
    }

    public boolean isImg() {
        return this.img;
    }

    public void setImg(boolean img) {
        this.img = img;
    }

    public String getDocId() {
        return this.docId;
    }

    public void setDocId(String docId) {
        this.docId = docId;
    }

    public String getDocType() {
        return this.docType;
    }

    public void setDocType(String docType) {
        this.docType = docType;
    }

    public boolean isImage() {
        return this.image;
    }

    public void setImage(boolean image) {
        this.image = image;
    }

    public boolean isHasRef() {
        return this.hasRef;
    }

    public void setHasRef(boolean hasRef) {
        this.hasRef = hasRef;
    }

    public boolean isQysFile() {
        return this.qysFile;
    }

    public void setQysFile(boolean qysFile) {
        this.qysFile = qysFile;
    }
}

