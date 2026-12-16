package com.bory.mes.production.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 工作中心主档，对应数据库表 work_center（Q089 / BORY-12-0168）。
 * <p>
 * 工作中心是车间（site）之下的产能组织单元：编码 WC-YYYYMM-XXXXX 由统一编码中心
 * WORK_CENTER 发号（口径对齐 Q048/Q062，取号前按存量最大流水抬升序列下界）；
 * 产线/班次为文本描述列，标准日产能 std_daily_capacity 是 PMC 排程对「日历未维护日」
 * 的兜底产能来源（同车间多个启用工作中心按求和口径，扣减算法细则移交产品裁定）。
 * 状态 ENABLED/DISABLED 与 site 主档口径一致；停用后不可被报工新引用，存量引用不动。
 * workshop_site_id 关联车间地点（site.id），主档改名走快照由查询侧 JOIN，不落快照列。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
@TableName("work_center")
public class WorkCenter extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工作中心编码（WC-YYYYMM-XXXXX，编码中心 WORK_CENTER 发号，创建后不可改） */
    private String wcCode;

    /** 工作中心名称 */
    @NotBlank(message = "工作中心名称不能为空")
    @Size(max = 128, message = "工作中心名称长度不能超过128个字符")
    private String wcName;

    /** 所属车间地点ID（site.id，usage=AREA/PLANT 层级） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workshopSiteId;

    /** 产线描述（如 SMT一线） */
    @Size(max = 64, message = "产线长度不能超过64个字符")
    private String productionLine;

    /** 班次（如 单班/两班倒/三班倒，文本描述，可空） */
    @Size(max = 32, message = "班次长度不能超过32个字符")
    private String shiftName;

    /** 标准日产能（合格品数量/天，PMC 未维护日历日的兜底产能来源） */
    @DecimalMin(value = "0", message = "标准产能不能为负数")
    private BigDecimal stdDailyCapacity;

    /** 产能计量单位说明（如 件/台，可空） */
    @Size(max = 32, message = "产能单位长度不能超过32个字符")
    private String capacityUom;

    /** 负责人 */
    @Size(max = 64, message = "负责人长度不能超过64个字符")
    private String ownerName;

    /** 状态：ENABLED 启用 / DISABLED 停用（与 site 主档口径一致） */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 所属车间名称（查询侧回填，非表列） */
    @TableField(exist = false)
    private String workshopSiteName;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getWcCode()
    {
        return wcCode;
    }

    public void setWcCode(String wcCode)
    {
        this.wcCode = wcCode;
    }

    public String getWcName()
    {
        return wcName;
    }

    public void setWcName(String wcName)
    {
        this.wcName = wcName;
    }

    public Long getWorkshopSiteId()
    {
        return workshopSiteId;
    }

    public void setWorkshopSiteId(Long workshopSiteId)
    {
        this.workshopSiteId = workshopSiteId;
    }

    public String getProductionLine()
    {
        return productionLine;
    }

    public void setProductionLine(String productionLine)
    {
        this.productionLine = productionLine;
    }

    public String getShiftName()
    {
        return shiftName;
    }

    public void setShiftName(String shiftName)
    {
        this.shiftName = shiftName;
    }

    public BigDecimal getStdDailyCapacity()
    {
        return stdDailyCapacity;
    }

    public void setStdDailyCapacity(BigDecimal stdDailyCapacity)
    {
        this.stdDailyCapacity = stdDailyCapacity;
    }

    public String getCapacityUom()
    {
        return capacityUom;
    }

    public void setCapacityUom(String capacityUom)
    {
        this.capacityUom = capacityUom;
    }

    public String getOwnerName()
    {
        return ownerName;
    }

    public void setOwnerName(String ownerName)
    {
        this.ownerName = ownerName;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }

    public String getWorkshopSiteName()
    {
        return workshopSiteName;
    }

    public void setWorkshopSiteName(String workshopSiteName)
    {
        this.workshopSiteName = workshopSiteName;
    }
}
