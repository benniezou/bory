package com.bory.hrm.common.domain;

import com.baomidou.mybatisplus.annotation.TableField;

import java.io.Serializable;

/**
 * HRM 模块审计字段基类（BE-03.2.1.2 已定方案）。
 *
 * <p>为什么不用 bory-common 的 BaseEntity：
 * 平台 BaseEntity 的 createBy / updateBy 是 String（RuoYi 系惯例存 username），
 * 而 HRM 的 DDL 列是 BIGINT（user_id）。直接继承会导致
 * "向 BIGINT 列写 'admin'" → 严格模式 ERROR 1366，或 audit 字段恒 NULL。
 *
 * <p>代价：不继承平台 BaseEntity 就失去它的 params（查询参数 Map）。
 * 因此 HRM 的查询条件一律走 DTO，时间范围等由 Mapper XML 或 Wrapper 显式构造。
 *
 * <p>注意：本类不含 remark。DDL 里没有 remark 列的表
 * （hr_employee_schedule_adjustment / *_generation / *_generation_detail）
 * 直接继承本类；有 remark 列的继承 {@link RemarkEntity}。
 */
public abstract class AuditBaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableField("create_by")
    private Long createBy;

    @TableField("create_time")
    private java.time.LocalDateTime createTime;

    @TableField("update_by")
    private Long updateBy;

    @TableField("update_time")
    private java.time.LocalDateTime updateTime;

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public java.time.LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(java.time.LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public java.time.LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(java.time.LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
