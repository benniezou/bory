package com.bory.system.service;

import com.bory.system.domain.SysUploadFile;

/**
 * 通用上传文件登记服务（BORY-12-0066）。
 * <p>
 * 上传登记 file_id/owner/业务类型，通用下载端点按登记结果做归属校验；
 * 未登记文件仅管理员可经通用端点下载（存量数据回填另见迁移脚本说明）。
 * </p>
 *
 * @author bory
 * @date 2026-12-22
 */
public interface ISysUploadFileService
{
    /**
     * 登记一个通用上传文件（幂等：同路径已登记时直接返回既有记录）。
     *
     * @param resourcePath 资源访问路径（含 /profile 前缀）
     * @param originalName 原始文件名
     * @param businessType 业务类型，为空时按 common 登记
     * @return 登记记录
     */
    SysUploadFile register(String resourcePath, String originalName, String businessType);

    /**
     * 按资源路径查询登记记录。
     *
     * @param resourcePath 资源访问路径（含 /profile 前缀）
     * @return 登记记录，未登记时返回 null
     */
    SysUploadFile getByResourcePath(String resourcePath);

    /**
     * 当前登录用户能否经通用下载端点下载该登记文件。
     * 管理员放行；未登记文件不放行；其余仅文件归属人可下载。
     *
     * @param file 登记记录（可为 null）
     * @return true 允许下载
     */
    boolean allowsDownload(SysUploadFile file);
}
