package com.bory.fms.base.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;

/**
 * FMS 实体公共列：房内审计列由 BaseEntity 提供，本类补齐更新人姓名与乐观锁。
 * <p>
 * 刻意不映射 {@code @TableLogic}：FMS 表的唯一键（如 voucher_id+line_no、period+subject+currency、
 * template_id+line_no、tax_code+effective_date）都不含 is_deleted，逻辑删除会留下占坑行，
 * 让草稿改行、同编码重建、模板重存直接撞唯一键。is_deleted 列保留但恒为 0；
 * 「不可删」的数据（已过账凭证、被引用科目/档案）由服务层真实引用检查拦截，而不是靠软删。
 */
public class FinanceBaseEntity extends BaseEntity
{
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    @TableField("is_deleted")
    private Integer isDeleted;

    @Version
    @TableField("version")
    private Integer version;

    public String getUpdateByName()
    {
        return updateByName;
    }

    public void setUpdateByName(String updateByName)
    {
        this.updateByName = updateByName;
    }

    public Integer getIsDeleted()
    {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted)
    {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
