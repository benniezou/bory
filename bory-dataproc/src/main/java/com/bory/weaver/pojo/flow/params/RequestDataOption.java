
package com.bory.weaver.pojo.flow.params;

import java.io.Serializable;

public class RequestDataOption
implements Serializable {
    private String content;
    private String targetId;
    private String optionId;
    private String type;
    private String fileId;
    private Long dataIndex;

    public String getFileId() {
        return this.fileId;
    }

    public void setFileId(String fileId) {
        this.fileId = fileId;
    }

    public Long getDataIndex() {
        return this.dataIndex;
    }

    public void setDataIndex(Long dataIndex) {
        this.dataIndex = dataIndex;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTargetId() {
        return this.targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public String getOptionId() {
        return this.optionId;
    }

    public void setOptionId(String optionId) {
        this.optionId = optionId;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }
}

