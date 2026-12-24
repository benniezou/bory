package com.bory.exchange.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

/**
 * 币种档案，对应数据库表 md_currency。
 * <p>
 * 币种列表与汇率数据分离：新增币种只需落一行档案，不改表结构。
 * minorUnit 表示金额（不是汇率）的默认小数位，换算结果按它舍入。
 * 审计字段与 remark 来自 {@link BaseEntity}（create_by/create_time/update_by/update_time）。
 * </p>
 *
 * @author bory
 */
@TableName("md_currency")
public class MdCurrency extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** ISO 币种编码，如 USD */
    private String currencyCode;

    /** 英文名称 */
    private String currencyName;

    /** 中文名称 */
    private String currencyNameCn;

    /** ISO 数字编码 */
    private String numericCode;

    /** 金额小数位（不是汇率精度） */
    private Integer minorUnit;

    /** 货币符号 */
    private String currencySymbol;

    /** 是否本位币：1 是 / 0 否（全库仅 CNY 为 1） */
    private Integer isBaseCurrency;

    /** 启用状态：1 启用 / 0 停用 */
    private Integer status;

    /** 排序号 */
    private Integer sortOrder;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getCurrencyName() { return currencyName; }
    public void setCurrencyName(String currencyName) { this.currencyName = currencyName; }

    public String getCurrencyNameCn() { return currencyNameCn; }
    public void setCurrencyNameCn(String currencyNameCn) { this.currencyNameCn = currencyNameCn; }

    public String getNumericCode() { return numericCode; }
    public void setNumericCode(String numericCode) { this.numericCode = numericCode; }

    public Integer getMinorUnit() { return minorUnit; }
    public void setMinorUnit(Integer minorUnit) { this.minorUnit = minorUnit; }

    public String getCurrencySymbol() { return currencySymbol; }
    public void setCurrencySymbol(String currencySymbol) { this.currencySymbol = currencySymbol; }

    public Integer getIsBaseCurrency() { return isBaseCurrency; }
    public void setIsBaseCurrency(Integer isBaseCurrency) { this.isBaseCurrency = isBaseCurrency; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
