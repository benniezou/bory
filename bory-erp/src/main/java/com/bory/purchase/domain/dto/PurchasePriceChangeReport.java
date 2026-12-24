package com.bory.purchase.domain.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购价格变化报表（BORY-12-0149 首批指标之三，只读聚合，按月环比）。
 * <p>
 * 取数来源为供应商价格主档 supplier_price 的 ACTIVE 有效价（del_flag='0'、
 * price_status='ACTIVE'、expiry_date &ge; effective_date 以剔除批 4 修复前的
 * 存量倒挂脏数据），经 supplier_capability 关联供应商与物料；同一
 * 「物料 + 供应商 + 币别」构成一条价格序列，按月取该月内最后生效价，
 * 只输出月内发生调价的期间，环比涨跌 =（本月价 - 上月价）/ 上月价 x 100。
 * 币别不同的序列不互相比较。
 */
public class PurchasePriceChangeReport
{
    private LocalDate beginDate;

    private LocalDate endDate;

    private List<PurchasePriceChangeLine> rows = new ArrayList<>();

    private String note;

    public LocalDate getBeginDate()
    {
        return beginDate;
    }

    public void setBeginDate(LocalDate beginDate)
    {
        this.beginDate = beginDate;
    }

    public LocalDate getEndDate()
    {
        return endDate;
    }

    public void setEndDate(LocalDate endDate)
    {
        this.endDate = endDate;
    }

    public List<PurchasePriceChangeLine> getRows()
    {
        return rows;
    }

    public void setRows(List<PurchasePriceChangeLine> rows)
    {
        this.rows = rows;
    }

    public String getNote()
    {
        return note;
    }

    public void setNote(String note)
    {
        this.note = note;
    }
}
