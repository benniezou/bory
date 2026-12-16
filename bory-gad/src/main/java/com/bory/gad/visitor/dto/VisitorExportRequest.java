package com.bory.gad.visitor.dto;

import java.util.List;
import java.util.Map;

/** 访客档案导出申请（仅白名单字段，永不含证件号）。 */
public class VisitorExportRequest {

    private Long companyId;

    /** 导出类型，当前仅支持 VISITOR */
    private String exportType;

    /** 查询条件快照：keyword / visitorCategory / visitorStatus / source */
    private Map<String, Object> querySnapshot;

    /** 导出字段（必须在白名单内，为空时取全部白名单字段） */
    private List<String> fields;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExportType() { return exportType; }
    public void setExportType(String exportType) { this.exportType = exportType; }
    public Map<String, Object> getQuerySnapshot() { return querySnapshot; }
    public void setQuerySnapshot(Map<String, Object> querySnapshot) { this.querySnapshot = querySnapshot; }
    public List<String> getFields() { return fields; }
    public void setFields(List<String> fields) { this.fields = fields; }
}
