package com.bory.gad.common.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 标准业务表基类：审计字段 + 乐观锁 + 逻辑删除 + remark。
 *
 * <p>不能直接复用平台 {@code com.bory.common.core.domain.BaseEntity}：
 * 平台 createBy/updateBy 是 String 且时间是 Date 的 gmtCreate/gmtModified，
 * 而 GAD 车辆相关表的 DDL 审计列是 BIGINT（user_id）+ DATETIME(3)，
 * 且包含 version_no / del_flag，直接继承会导致写 BIGINT 列失败或列名不存在。
 *
 * <p>DDL 对应：
 * <pre>
 *   create_by  BIGINT      DEFAULT NULL
 *   create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
 *   update_by  BIGINT      DEFAULT NULL
 *   update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
 *   remark     VARCHAR(500) DEFAULT NULL
 *   version_no INT         NOT NULL DEFAULT 0
 *   del_flag   CHAR(1)     NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）'
 * </pre>
 *
 * <p>del_flag 的 value/delval 与全库统一口径 0/2 一致，不要改成 0/1。
 */
public abstract class StdEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableField("create_by")
    private Long createBy;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_by")
    private Long updateBy;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("remark")
    private String remark;

    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo) {
        this.versionNo = versionNo;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
