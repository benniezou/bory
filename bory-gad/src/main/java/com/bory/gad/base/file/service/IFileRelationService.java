package com.bory.gad.base.file.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.file.dto.FileRelationBindRequest;
import com.bory.gad.base.file.dto.FileRelationQuery;
import com.bory.gad.base.file.vo.FileRelationVO;

/** GAD 公共附件关系服务：跨业务域的文件绑定 / 解绑 / 查询。 */
public interface IFileRelationService {

    IPage<FileRelationVO> page(FileRelationQuery query);

    FileRelationVO detail(Long companyId, Long id);

    String bind(FileRelationBindRequest request, String rawKey);

    void unbind(Long companyId, Long id, String reason, String rawKey);
}
