package com.bory.dms.handler;

/**
 * 文件业务适配器 SPI：业务模块通过实现该接口接入统一文件管理，公共文件模块不感知业务实体。
 */
public interface FileBusinessHandler
{
    /**
     * 业务类型编码（与 sys_file_business_type.business_type 对应）。
     */
    String getBusinessType();

    /**
     * 校验业务记录是否存在。
     */
    boolean exists(Long companyId, Long businessId);

    /**
     * 校验业务记录是否属于当前公司。
     */
    boolean belongsToCompany(Long companyId, Long businessId);

    /**
     * 校验用户是否可以管理该业务记录的附件（绑定/解绑）。
     */
    boolean canManageAttachment(Long userId, Long companyId, Long businessId);

    /**
     * 校验用户是否可以查看该业务记录的附件（下载/预览/查询）。
     */
    boolean canViewAttachment(Long userId, Long companyId, Long businessId);
}
