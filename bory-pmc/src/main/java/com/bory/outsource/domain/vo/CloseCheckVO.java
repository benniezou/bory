package com.bory.outsource.domain.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 结案「三清」校验结果：单清、料清账平、模归，以及逐项明细。
 * <p>前端先预览本结构，再确认关闭；{@link #isPass()} 为三项与。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class CloseCheckVO
{
    /** 单清：无草稿单据 / 无待检记录 / 无未确认退补料 */
    private boolean singleClear;

    /** 料清账平：超损已处理、外协仓库存非负，且全部本厂供料行 发料 - 消耗 - 退回 = 0 */
    private boolean materialClear;

    /** 模归：全部模具不在供应商处，且无未归还的 OUT 流转单 */
    private boolean moldReturned;

    /** 逐项校验明细 */
    private final List<CloseCheckItem> details = new ArrayList<>();

    /** 三项全部通过才允许关闭 */
    public boolean isPass()
    {
        return singleClear && materialClear && moldReturned;
    }

    public void addItem(String code, String label, boolean pass, String message)
    {
        details.add(new CloseCheckItem(code, label, pass, message));
    }

    public boolean isSingleClear()
    {
        return singleClear;
    }

    public void setSingleClear(boolean singleClear)
    {
        this.singleClear = singleClear;
    }

    public boolean isMaterialClear()
    {
        return materialClear;
    }

    public void setMaterialClear(boolean materialClear)
    {
        this.materialClear = materialClear;
    }

    public boolean isMoldReturned()
    {
        return moldReturned;
    }

    public void setMoldReturned(boolean moldReturned)
    {
        this.moldReturned = moldReturned;
    }

    public List<CloseCheckItem> getDetails()
    {
        return details;
    }

    /**
     * 单项校验结果。
     */
    public static class CloseCheckItem
    {
        /**
         * 校验码：DOC_DRAFT / QC_PENDING / RETURN_UNCONFIRMED（单清）；
         * OVER_LOSS_UNHANDLED / OUTSIDE_STOCK_NEGATIVE / MATERIAL_BALANCE（料清）；
         * MOLD_TRANSFER_OPEN / MOLD_RETURN（模归）
         */
        private final String code;

        /** 展示名称 */
        private final String label;

        /** 是否通过 */
        private final boolean pass;

        /** 未通过时的提示 */
        private final String message;

        public CloseCheckItem(String code, String label, boolean pass, String message)
        {
            this.code = code;
            this.label = label;
            this.pass = pass;
            this.message = message;
        }

        public String getCode()
        {
            return code;
        }

        public String getLabel()
        {
            return label;
        }

        public boolean isPass()
        {
            return pass;
        }

        public String getMessage()
        {
            return message;
        }
    }
}
