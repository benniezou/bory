package com.bory.gad.common.domain;

import com.baomidou.mybatisplus.annotation.TableField;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 追加式事实表基类（车辆状态历史等）。
 *
 * <p>这类表没有 update_by / update_time / del_flag / remark：
 * 历史一旦写入即不可修改、不可逻辑删除。
 *
 * <p>DDL 对应：
 * <pre>
 *   create_by  BIGINT      DEFAULT NULL
 *   changed_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
 * </pre>
 */
public abstract class AppendOnlyEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableField("create_by")
    private Long createBy;

    @TableField("changed_at")
    private LocalDateTime changedAt;

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(LocalDateTime changedAt) {
        this.changedAt = changedAt;
    }
}
