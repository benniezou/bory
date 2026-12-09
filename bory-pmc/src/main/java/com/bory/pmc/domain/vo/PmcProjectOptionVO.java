package com.bory.pmc.domain.vo;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 项目下拉选项（只读，来源 pm_project）
 * <p>
 * 需求来源类型 PROJECT 只提供「这批需求属于哪个项目」的归集口径：
 * pm_project_requirement 是软件需求条目表，无物料无数量，物料行由计划员手工录入。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcProjectOptionVO
{
    /** 项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 项目编号 */
    private String projectNo;

    /** 项目名称 */
    private String projectName;

    /** 项目状态字典值 */
    private String status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getProjectNo() { return projectNo; }
    public void setProjectNo(String projectNo) { this.projectNo = projectNo; }

    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
