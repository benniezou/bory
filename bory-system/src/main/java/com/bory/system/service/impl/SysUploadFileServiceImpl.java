package com.bory.system.service.impl;

import java.util.Date;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.domain.SysUploadFile;
import com.bory.system.mapper.SysUploadFileMapper;
import com.bory.system.service.ISysUploadFileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 通用上传文件登记服务实现（BORY-12-0066）。
 * <p>
 * 登记只增不改；下载授权口径：管理员放行、归属人放行、未登记拒绝
 * （存量未登记文件的回填/过渡策略需业务裁定，见工单回报）。
 * </p>
 *
 * @author bory
 * @date 2026-12-22
 */
@Service
public class SysUploadFileServiceImpl implements ISysUploadFileService
{
    private static final Logger log = LoggerFactory.getLogger(SysUploadFileServiceImpl.class);

    /** 默认业务类型：通用上传暂存 */
    public static final String DEFAULT_BUSINESS_TYPE = "common";

    @Autowired
    private SysUploadFileMapper uploadFileMapper;

    @Override
    public SysUploadFile register(String resourcePath, String originalName, String businessType)
    {
        if (StringUtils.isEmpty(resourcePath))
        {
            throw new ServiceException("文件登记失败：资源路径为空");
        }
        SysUploadFile existing = getByResourcePath(resourcePath);
        if (existing != null)
        {
            // 幂等：同名路径重复登记（重试/并发）复用既有记录，不产生第二归属
            return existing;
        }
        SysUploadFile file = new SysUploadFile();
        file.setResourcePath(resourcePath);
        file.setOriginalName(StringUtils.nvl(originalName, ""));
        file.setBusinessType(StringUtils.isNotEmpty(businessType) ? businessType : DEFAULT_BUSINESS_TYPE);
        file.setOwnerUserId(SecurityUtils.getUserId());
        file.setOwnerDeptId(SecurityUtils.getDeptId());
        file.setCreateBy(SecurityUtils.getUsername());
        file.setCreateTime(new Date());
        try
        {
            uploadFileMapper.insert(file);
        }
        catch (Exception e)
        {
            // 登记失败必须让上传调用方感知：未登记文件后续仅管理员可下载，不能静默成功
            log.error("上传文件登记失败 path={}", resourcePath, e);
            throw new ServiceException("上传文件登记失败：" + e.getMessage());
        }
        return file;
    }

    @Override
    public SysUploadFile getByResourcePath(String resourcePath)
    {
        if (StringUtils.isEmpty(resourcePath))
        {
            return null;
        }
        return uploadFileMapper.selectOne(
                Wrappers.<SysUploadFile>lambdaQuery().eq(SysUploadFile::getResourcePath, resourcePath).last("limit 1"));
    }

    @Override
    public boolean allowsDownload(SysUploadFile file)
    {
        // 管理员：应急兜底通道（审计留痕在下载端点）
        if (SecurityUtils.isAdmin())
        {
            return true;
        }
        if (file == null)
        {
            return false;
        }
        Long userId = SecurityUtils.getUserId();
        return userId != null && userId.equals(file.getOwnerUserId());
    }
}
