package com.bory.pm.domain.dto;

/**
 * 任务成员保存项
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmTaskMemberSaveDTO
{
    /** 用户ID */
    private Long userId;
    /** RESPONSIBLE共同责任人 / COLLABORATOR协作人 */
    private String roleCode;
    /** 是否主联系人：同一任务最多一人，可为空 */
    private Integer isPrimary;
    /** 个人职责/交付范围 */
    private String responsibility;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    public String getResponsibility() { return responsibility; }
    public void setResponsibility(String responsibility) { this.responsibility = responsibility; }
}
