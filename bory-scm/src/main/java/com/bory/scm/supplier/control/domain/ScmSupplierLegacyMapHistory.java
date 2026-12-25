package com.bory.scm.supplier.control.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 新旧供应商主档映射变更历史（表 scm_supplier_legacy_map_history，仅追加）。
 * before_mapping_status 为 NULL 表示该映射行首次登记；不可更新、不可删除由服务与权限层保证。
 */
@TableName("scm_supplier_legacy_map_history")
public class ScmSupplierLegacyMapHistory implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long mapId;
    private Long legacySupplierId;
    private String beforeMappingStatus;
    private String afterMappingStatus;
    private Long beforeScmSupplierId;
    private Long afterScmSupplierId;
    private String changeReason;
    private Long changedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime changedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMapId() { return mapId; }
    public void setMapId(Long mapId) { this.mapId = mapId; }
    public Long getLegacySupplierId() { return legacySupplierId; }
    public void setLegacySupplierId(Long legacySupplierId) { this.legacySupplierId = legacySupplierId; }
    public String getBeforeMappingStatus() { return beforeMappingStatus; }
    public void setBeforeMappingStatus(String beforeMappingStatus) { this.beforeMappingStatus = beforeMappingStatus; }
    public String getAfterMappingStatus() { return afterMappingStatus; }
    public void setAfterMappingStatus(String afterMappingStatus) { this.afterMappingStatus = afterMappingStatus; }
    public Long getBeforeScmSupplierId() { return beforeScmSupplierId; }
    public void setBeforeScmSupplierId(Long beforeScmSupplierId) { this.beforeScmSupplierId = beforeScmSupplierId; }
    public Long getAfterScmSupplierId() { return afterScmSupplierId; }
    public void setAfterScmSupplierId(Long afterScmSupplierId) { this.afterScmSupplierId = afterScmSupplierId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Long getChangedBy() { return changedBy; }
    public void setChangedBy(Long changedBy) { this.changedBy = changedBy; }
    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }
}
