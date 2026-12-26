package com.bory.fms.asset.service.impl.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.bory.common.utils.StringUtils;
import com.bory.system.service.IBusinessCodeService;

/**
 * IT 设备档案编号支持：四张档案表（电脑/便携/信息设备/服务器）共用编码规则 IT_DEVICE。
 * 发号必须跨 bean 调用，编码中心的 REQUIRES_NEW 才生效（见 BusinessCodeServiceImpl 类注释）。
 */
@Component
public class AssetDeviceCodeSupport
{
    /** 编码规则标识：IT-yyyyMM-NNNN，按月重置（sql/migration/20261210_it_device_codes.sql） */
    private static final String RULE_CODE_IT_DEVICE = "IT_DEVICE";

    @Autowired
    private IBusinessCodeService businessCodeService;

    /** 新增行取号 */
    public String next()
    {
        return businessCodeService.generate(RULE_CODE_IT_DEVICE);
    }

    /** 已有编号原样保留，空号才补发（回填前的历史行、外部导入行） */
    public String ensure(String currentCode)
    {
        return StringUtils.isNotBlank(currentCode) ? currentCode.trim() : next();
    }
}
