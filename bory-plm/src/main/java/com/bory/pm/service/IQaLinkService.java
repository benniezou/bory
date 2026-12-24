package com.bory.pm.service;

import com.bory.pm.domain.ProjectQaLink;
import com.bory.pm.domain.dto.QaLinkSaveDTO;
import java.util.List;

/**
 * 试制品质检验批次关联服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IQaLinkService
{
    /** 按项目（可选再按试制）查询关联的检验批次 */
    List<ProjectQaLink> listQaLinks(Long projectId, Long prototypeId);

    /** 关联检验批次：仅校验正整数ID，不做跨模块校验 */
    Long linkQa(QaLinkSaveDTO dto);

    boolean unlinkQa(Long id);
}
