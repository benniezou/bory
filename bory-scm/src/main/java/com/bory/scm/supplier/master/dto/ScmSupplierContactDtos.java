package com.bory.scm.supplier.master.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * SCM G01 供应商联系人请求对象。
 */
public final class ScmSupplierContactDtos
{
    private ScmSupplierContactDtos()
    {
    }

    public record ContactRoleSelection(
            @NotNull(message = "职责ID不能为空") Long contactTypeId,
            Integer isPrimary)
    {
    }

    public record SaveRequest(
            Long supplierId,
            @NotBlank(message = "联系人姓名不能为空")
            @Size(max = 100, message = "联系人姓名不能超过100个字符") String contactName,
            @Size(max = 100, message = "联系人英文姓名不能超过100个字符") String contactNameEn,
            @Size(max = 16, message = "性别编码不能超过16个字符") String genderCode,
            @Size(max = 40, message = "手机号码不能超过40个字符") String mobile,
            @Size(max = 40, message = "固定电话不能超过40个字符") String telephone,
            @Size(max = 254, message = "邮箱不能超过254个字符") String email,
            @Size(max = 100, message = "职务不能超过100个字符") String positionName,
            @Size(max = 100, message = "部门不能超过100个字符") String departmentName,
            @Size(max = 16, message = "首选语言不能超过16个字符") String preferredLanguage,
            Integer isActive,
            @Size(max = 500, message = "备注不能超过500个字符") String remark,
            List<ContactRoleSelection> roles,
            @Size(max = 500, message = "变更原因不能超过500个字符") String changeReason)
    {
    }
}
