package com.bory.scm.supplier.site.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * SCM G02 供应商地点请求对象。
 */
public final class ScmSupplierSiteDtos
{
    private ScmSupplierSiteDtos()
    {
    }

    public static class Query
    {
        private Long supplierId;
        private String keyword;
        private String status;
        private String usageCode;

        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getUsageCode() { return usageCode; }
        public void setUsageCode(String usageCode) { this.usageCode = usageCode; }
    }

    public record UsageSelection(
            @NotBlank(message = "地点用途编码不能为空")
            @Size(max = 32, message = "地点用途编码不能超过32个字符") String usageCode,
            Integer isPrimary)
    {
    }

    public record SaveRequest(
            Long supplierId,
            @NotBlank(message = "地点名称不能为空")
            @Size(max = 128, message = "地点名称不能超过128个字符") String siteName,
            @Size(max = 2, message = "国家/地区代码不能超过2个字符") String countryCode,
            @Size(max = 100, message = "省/州不能超过100个字符") String province,
            @Size(max = 100, message = "城市不能超过100个字符") String city,
            @Size(max = 100, message = "区/县不能超过100个字符") String district,
            @Size(max = 500, message = "详细地址不能超过500个字符") String address,
            @Digits(integer = 3, fraction = 8, message = "经度最多3位整数、8位小数") BigDecimal longitude,
            @Digits(integer = 2, fraction = 8, message = "纬度最多2位整数、8位小数") BigDecimal latitude,
            @Size(max = 100, message = "地点联系人姓名不能超过100个字符") String contactName,
            @Size(max = 40, message = "地点联系电话不能超过40个字符") String contactPhone,
            String status,
            List<@Valid UsageSelection> usages,
            Integer version,
            @Size(max = 500, message = "变更原因不能超过500个字符") String changeReason)
    {
    }
}
