package com.bory.pmc.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 齐套检查单（执行层模拟的结果头），对应表 pmc_kit_check
 * <p>
 * 与 MRP 缺料、releaseMo 锁料三者的边界：
 * MRP 缺口 = 计划层净缺口快照；releaseMo = 单工单 FIFO 真实预占；
 * 本表 = 按优先级+交期把供应依次分给多张待下达工单的模拟结果，全程不写 inv_reservation。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_kit_check")
public class PmcKitCheck extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 齐套检查单号（KIT-YYYYMM-XXXXX，编码中心 PMC_KIT_CHECK 发号） */
    private String checkNo;

    /** 检查类型：字典 erp_pmc_kit_check_type（SIMULATION模拟齐套/RELEASE下达复核） */
    private String checkType;

    /** 检查范围：字典 erp_pmc_kit_scope（ALL/SITE/SCHEDULE） */
    private String scopeType;

    /** 范围引用ID（site.id 或 pmc_schedule_plan.id；ALL为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long scopeRefId;

    /** 范围引用编码快照 */
    private String scopeRefNo;

    /** 参与检查的工单数 */
    private Integer orderCount;

    /** 可齐套工单数 */
    private Integer kittedCount;

    /** 缺料工单数 */
    private Integer shortageCount;

    /** 缺料物料种类数 */
    private Integer shortageMaterialCount;

    /** 检查时点 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkTime;

    /** 检查状态：字典 erp_pmc_kit_check_status（RUNNING/COMPLETED/FAILED） */
    private String status;

    /** 失败原因 */
    private String errorMessage;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCheckNo() { return checkNo; }
    public void setCheckNo(String checkNo) { this.checkNo = checkNo; }

    public String getCheckType() { return checkType; }
    public void setCheckType(String checkType) { this.checkType = checkType; }

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }

    public Long getScopeRefId() { return scopeRefId; }
    public void setScopeRefId(Long scopeRefId) { this.scopeRefId = scopeRefId; }

    public String getScopeRefNo() { return scopeRefNo; }
    public void setScopeRefNo(String scopeRefNo) { this.scopeRefNo = scopeRefNo; }

    public Integer getOrderCount() { return orderCount; }
    public void setOrderCount(Integer orderCount) { this.orderCount = orderCount; }

    public Integer getKittedCount() { return kittedCount; }
    public void setKittedCount(Integer kittedCount) { this.kittedCount = kittedCount; }

    public Integer getShortageCount() { return shortageCount; }
    public void setShortageCount(Integer shortageCount) { this.shortageCount = shortageCount; }

    public Integer getShortageMaterialCount() { return shortageMaterialCount; }
    public void setShortageMaterialCount(Integer shortageMaterialCount) { this.shortageMaterialCount = shortageMaterialCount; }

    public LocalDateTime getCheckTime() { return checkTime; }
    public void setCheckTime(LocalDateTime checkTime) { this.checkTime = checkTime; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
