package com.bory.scm.supplier.management.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevel;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevelChange;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTag;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTagRel;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.LevelChangeQuery;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.LevelChangeRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.LevelQuery;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagAssignRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagCreateRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagQuery;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagRelQuery;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.LevelChangeVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.LevelVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.TagRelVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.TagVO;

public interface IScmSupplierManagementService
{
    IPage<LevelVO> pageLevels(Page<ScmSupplierManagementLevel> page, LevelQuery query);

    LevelVO levelDetail(Long levelId);

    IPage<TagVO> pageTags(Page<ScmSupplierManagementTag> page, TagQuery query);

    TagVO createTag(TagCreateRequest request, Long operatorId);

    TagRelVO assignTag(TagAssignRequest request, Long operatorId);

    TagRelVO endTagRelation(Long relId, Long operatorId);

    IPage<TagRelVO> pageTagRelations(Page<ScmSupplierManagementTagRel> page, TagRelQuery query);

    IPage<LevelChangeVO> pageLevelChanges(Page<ScmSupplierManagementLevelChange> page,
            LevelChangeQuery query);

    LevelChangeVO levelChangeDetail(Long changeId);

    LevelChangeVO createLevelChange(LevelChangeRequest request, Long operatorId);

    LevelChangeVO approveLevelChange(Long changeId, Long operatorId);

    LevelChangeVO rejectLevelChange(Long changeId, Long operatorId);
}
