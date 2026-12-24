package com.bory.mes.mold.service;

import com.bory.mes.mold.domain.dto.MoldFileDTO;

/**
 * 模具附件服务（design §4.2.3）
 * <p>
 * 文件本体由项目通用上传接口（/common/upload）存储，本层只落元数据；
 * mold_file 物理删除、自持 create_by/create_time。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldFileService
{
    /**
     * 登记附件元数据：创建人/创建时间由服务端写入，分类缺省不填。
     *
     * @return 新记录ID
     */
    Long insertFile(Long moldId, MoldFileDTO dto, String operator);

    /**
     * 删除附件（物理删除，不删磁盘文件）。
     */
    void deleteFile(Long moldId, Long id);
}
