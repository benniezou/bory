package com.bory.eam.equipment.domain.vo;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.util.ArrayList;
import java.util.List;

/**
 * 批量引入设备结果。
 *
 * @author bory
 */
public class AssetImportResultVO
{
    /** 成功引入数 */
    private int successCount;

    /** 跳过数 */
    private int skipCount;

    /** 跳过明细 */
    private List<SkipItem> skipped = new ArrayList<>();

    public int getSuccessCount() { return successCount; }
    public void setSuccessCount(int successCount) { this.successCount = successCount; }

    public int getSkipCount() { return skipCount; }
    public void setSkipCount(int skipCount) { this.skipCount = skipCount; }

    public List<SkipItem> getSkipped() { return skipped; }
    public void setSkipped(List<SkipItem> skipped) { this.skipped = skipped; }

    /**
     * 跳过原因明细。
     */
    public static class SkipItem
    {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long assetId;

        private String assetCode;

        private String assetName;

        /** 跳过原因 */
        private String reason;

        public SkipItem()
        {
        }

        public SkipItem(Long assetId, String assetCode, String assetName, String reason)
        {
            this.assetId = assetId;
            this.assetCode = assetCode;
            this.assetName = assetName;
            this.reason = reason;
        }

        public Long getAssetId() { return assetId; }
        public void setAssetId(Long assetId) { this.assetId = assetId; }

        public String getAssetCode() { return assetCode; }
        public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
