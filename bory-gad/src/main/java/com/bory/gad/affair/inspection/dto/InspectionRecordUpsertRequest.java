package com.bory.gad.affair.inspection.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 行政巡检记录新增/修改请求。 */
public class InspectionRecordUpsertRequest {

    private Long id;

    private Long companyId;

    private Long planId;

    private String inspectionType;

    private Long locationId;

    private String locationSnapshot;

    private LocalDateTime inspectionAt;

    private String summary;

    private List<InspectionResultInput> results;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLocationSnapshot() { return locationSnapshot; }
    public void setLocationSnapshot(String locationSnapshot) { this.locationSnapshot = locationSnapshot; }
    public LocalDateTime getInspectionAt() { return inspectionAt; }
    public void setInspectionAt(LocalDateTime inspectionAt) { this.inspectionAt = inspectionAt; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public List<InspectionResultInput> getResults() { return results; }
    public void setResults(List<InspectionResultInput> results) { this.results = results; }
}
