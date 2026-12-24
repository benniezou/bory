package com.bory.gad.visitor.dto;

/**
 * 访客导入单行入参（历史台账低敏字段）。
 *
 * <p>结构上刻意不含证件号/证件类型字段：05.12 D09 禁止导入证件号，无任何例外通道。
 */
public class VisitorImportRowInput {

    /** 原文件行号，为空时按上传顺序从 1 递增 */
    private Integer lineNo;

    /** 来源系统记录键（幂等追溯用） */
    private String sourceKey;

    private String visitorName;

    private String unitName;

    private String mobile;

    private String visitorCategory;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getSourceKey() { return sourceKey; }
    public void setSourceKey(String sourceKey) { this.sourceKey = sourceKey; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
}
