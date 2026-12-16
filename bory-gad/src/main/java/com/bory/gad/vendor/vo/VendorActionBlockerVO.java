package com.bory.gad.vendor.vo;

/**
 * 动作阻止原因。
 *
 * <p>前端详情页要把「为什么不能关闭」逐条展示出来，所以这里必须带来源模块与关联业务 ID，
 * 光有一句 message 无法让用户去处理（比如「合同未终止：HT-2026-001」）。
 */
public class VendorActionBlockerVO {

    private String code;

    private String message;

    private String sourceModule;

    private String relatedBusinessId;

    public VendorActionBlockerVO() {
    }

    public VendorActionBlockerVO(String code, String message,
                                          String sourceModule, String relatedBusinessId) {
        this.code = code;
        this.message = message;
        this.sourceModule = sourceModule;
        this.relatedBusinessId = relatedBusinessId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getSourceModule() {
        return sourceModule;
    }

    public void setSourceModule(String sourceModule) {
        this.sourceModule = sourceModule;
    }

    public String getRelatedBusinessId() {
        return relatedBusinessId;
    }

    public void setRelatedBusinessId(String relatedBusinessId) {
        this.relatedBusinessId = relatedBusinessId;
    }
}
