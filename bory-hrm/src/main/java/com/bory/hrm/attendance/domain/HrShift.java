package com.bory.hrm.attendance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.hrm.common.domain.HrRemarkEntity;

/**
 * 班次版本主表 hr_shift。
 *
 * <p>一个 shift_code 对应多行（DRAFT / ACTIVE / SUPERSEDED）。
 * 唯一键 uk_att_shift_active_code 保证同公司同码只有一个 ACTIVE。
 *
 * <p>DDL 中的 active_shift_code 是 STORED 生成列，不映射到实体
 * （写它会被 MySQL 拒绝：ERROR 3105 The value specified for generated column）。
 */
@TableName("hr_shift")
public class HrShift extends HrRemarkEntity {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("shift_code")
    private String shiftCode;

    @TableField("shift_name")
    private String shiftName;

    @TableField("version_no")
    private Integer versionNo;

    @TableField("status")
    private String status;

    /**
     * 逻辑删除。DDL：CHAR(1) NOT NULL DEFAULT '0'，CHECK IN ('0','2')。
     * value/delval 与全库统一口径 0/2 一致，不要改 0/1。
     */
    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getShiftCode() {
        return shiftCode;
    }

    public void setShiftCode(String shiftCode) {
        this.shiftCode = shiftCode;
    }

    public String getShiftName() {
        return shiftName;
    }

    public void setShiftName(String shiftName) {
        this.shiftName = shiftName;
    }

    public Integer getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo) {
        this.versionNo = versionNo;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
