package com.bory.gad.vendor.gateway;

import java.util.List;
import java.util.Set;

/**
 * GAD 访问公共文件服务的端口。
 *
 * <p>实现必须由文件服务提供，GAD 不得直接读文件表。
 * 校验内容：上传人/所属公司是否有权绑定该文件、文件是否存在且未被删除。
 *
 * <p>当前没有实现，服务层 fail-closed：附件相关写入会被拒绝，
 * 而不是插入一条 file_name_snapshot 为空的附件记录。
 */
public interface VendorFileGateway {

    /**
     * 批量校验文件可用性（写路径）。
     *
     * @param businessType 业务类型，用于文件服务侧判断绑定策略，传 "GAD_SERVICE_PROVIDER"
     */
    List<VendorFileSnapshot> validateFiles(Long companyId, List<Long> fileIds, String businessType);

    /**
     * 批量查询「当前用户可预览」的文件 ID（读路径）。
     *
     * <p>与 {@link #validateFiles} 分开：写路径关心「能不能绑定」，
     * 读路径关心「当前用户能不能预览」。把可绑定当成可预览，
     * 会出现「上传人能看、别人也能看」的越权预览。
     *
     * <p>返回的 ID 之外一律视为不可预览；实现缺失时调用方按「全部不可预览」处理，
     * 并且不返回任何下载地址——预览地址必须由文件服务临时授权签发。
     */
    Set<Long> getPreviewableFileIds(Long companyId, List<Long> fileIds);
}
