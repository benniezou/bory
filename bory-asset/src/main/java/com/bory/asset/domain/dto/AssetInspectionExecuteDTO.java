package com.bory.asset.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 执行点检入参
 * <p>
 * 结论以服务端判定为准：NUMERIC 越界强制 ABNORMAL；BOOLEAN 必须由前端给出结论且异常需填描述。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInspectionExecuteDTO
{
    /** 资产ID */
    @NotNull(message = "资产不能为空")
    private Long assetId;

    /** 模板ID */
    @NotNull(message = "点检模板不能为空")
    private Long templateId;

    /** 点检时间（空取当前时间） */
    private LocalDateTime inspectTime;

    /** 各项检查结果 */
    private List<ItemResult> items = new ArrayList<>();

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }

    public LocalDateTime getInspectTime() { return inspectTime; }
    public void setInspectTime(LocalDateTime inspectTime) { this.inspectTime = inspectTime; }

    public List<ItemResult> getItems() { return items; }
    public void setItems(List<ItemResult> items) { this.items = items; }

    /**
     * 单项点检结果
     */
    public static class ItemResult
    {
        /** 模板明细项ID */
        private Long templateItemId;

        /** 实测值（NUMERIC 必填） */
        private BigDecimal measuredVal;

        /** 单项结论：NORMAL/ABNORMAL（NUMERIC 可空，越界由服务端强制 ABNORMAL） */
        private String checkResult;

        /** 异常描述（异常项必填） */
        @Size(max = 500, message = "异常描述长度不能超过500个字符")
        private String abnormalDesc;

        public Long getTemplateItemId() { return templateItemId; }
        public void setTemplateItemId(Long templateItemId) { this.templateItemId = templateItemId; }

        public BigDecimal getMeasuredVal() { return measuredVal; }
        public void setMeasuredVal(BigDecimal measuredVal) { this.measuredVal = measuredVal; }

        public String getCheckResult() { return checkResult; }
        public void setCheckResult(String checkResult) { this.checkResult = checkResult; }

        public String getAbnormalDesc() { return abnormalDesc; }
        public void setAbnormalDesc(String abnormalDesc) { this.abnormalDesc = abnormalDesc; }
    }
}
