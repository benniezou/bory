package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectBomHistory;
import com.bory.pm.domain.PmProjectBomLink;
import com.bory.pm.domain.PmProjectRdProfile;
import com.bory.pm.domain.dto.PmBomLinkDTO;
import com.bory.pm.domain.dto.PmRdProfileSaveDTO;
import com.bory.pm.domain.vo.PmRdDetailVO;
import java.util.List;

/**
 * 研发扩展档与项目BOM关联服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmRdService
{
    /** 分页查询研发扩展档 */
    IPage<PmProjectRdProfile> pageRdProfiles(Page<PmProjectRdProfile> page, PmProjectRdProfile query);

    /** 研发概览：扩展档 + 生效BOM关联 + BOM变更履历 */
    PmRdDetailVO getRdDetail(Long projectId);

    /** 新增研发扩展档：每项目唯一 */
    Long createRdProfile(PmRdProfileSaveDTO dto);

    boolean updateRdProfile(PmRdProfileSaveDTO dto);

    /** 删除研发扩展档（软删），项目恢复无扩展档状态 */
    boolean deleteRdProfile(Long projectId);

    /** 关联BOM：每项目仅一条生效关联，替换时同事务软删旧关联并写履历 */
    Long linkBom(PmBomLinkDTO dto);

    /** 取消BOM关联：写履历后软删生效关联 */
    boolean unlinkBom(Long projectId);

    List<PmProjectBomHistory> listBomHistories(Long projectId);

    /** 项目当前生效BOM关联，无则 null */
    PmProjectBomLink getActiveBomLink(Long projectId);
}
