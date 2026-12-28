package com.bory.sop.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.support.BusinessNumberGenerator;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.sop.domain.SopCategory;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.domain.vo.SopReadStandardVO;
import com.bory.sop.domain.vo.SopStandardVO;
import com.bory.sop.mapper.SopCategoryMapper;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopMasterService;
import com.bory.sop.support.SopConstants;

/**
 * SOP 主档服务实现：sop_code 走编码中心且创建后不可改；X10 状态分列——
 * changeStatus 只动主档 status，绝不读写 sop_version（主档状态与版本状态不得互推）。
 */
@Service
public class SopMasterServiceImpl implements ISopMasterService
{
    @Autowired
    private SopMasterMapper masterMapper;

    @Autowired
    private SopCategoryMapper categoryMapper;

    @Autowired
    private SopVersionMapper versionMapper;

    @Autowired
    private BusinessNumberGenerator numberGenerator;

    @Override
    public IPage<SopStandardVO> page(SopMaster query, int pageNum, int pageSize)
    {
        Page<SopStandardVO> page = new Page<>(Math.max(pageNum, 1),
                Math.min(Math.max(pageSize, 1), SopConstants.MAX_PAGE_SIZE));
        List<SopStandardVO> rows = masterMapper.selectStandardPage(page, query);
        page.setRecords(rows);
        return page;
    }

    @Override
    public List<SopReadStandardVO> listActiveEffectiveStandards()
    {
        return masterMapper.selectActiveEffectiveStandards();
    }

    @Override
    public SopMaster getInfo(Long id)
    {
        SopMaster master = masterMapper.selectById(id);
        if (master == null)
        {
            throw new ServiceException("SOP 主档不存在: " + id);
        }
        return master;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(SopMaster master, Long operatorId)
    {
        requireText(master.getSopName(), "SOP 名称不能为空");
        requireText(master.getOwnerUserId() == null ? null : "1", "责任人不能为空");
        requireCategoryEnabled(master.getCategoryId());
        if (master.getSopCode() != null && !master.getSopCode().isBlank())
        {
            throw new ServiceException("sop_code 由编码中心生成，创建时不得传入");
        }
        master.setId(null);
        master.setSopCode(numberGenerator.next(SopConstants.NUMBER_SOP_MASTER, null));
        if (master.getStatus() == null || master.getStatus().isBlank())
        {
            master.setStatus(SopConstants.MASTER_ACTIVE);
        }
        if (master.getRiskLevel() == null || master.getRiskLevel().isBlank())
        {
            master.setRiskLevel("NORMAL");
        }
        if (master.getSafetyFlag() == null)
        {
            master.setSafetyFlag(0);
        }
        if (master.getKeyProcessFlag() == null)
        {
            master.setKeyProcessFlag(0);
        }
        master.setCurrentEffectiveVersionId(null);
        masterMapper.insert(master);
        // 首个草稿版本（version_seq=1，人读编号 V1.0）
        SopVersion version = new SopVersion();
        version.setSopId(master.getId());
        version.setVersionSeq(1);
        version.setVersionNo("V1.0");
        version.setVersionStatus(SopVersionStatus.DRAFT.name());
        versionMapper.insert(version);
        return master.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SopMaster master, Long operatorId)
    {
        SopMaster current = getInfo(master.getId());
        if (master.getSopCode() != null && !master.getSopCode().equals(current.getSopCode()))
        {
            throw new ServiceException("sop_code 创建后不可改");
        }
        // 主档编辑接口不接受版本状态语义字段（X10 对齐：状态互不推导）
        master.setSopCode(null);
        master.setStatus(null);
        master.setCurrentEffectiveVersionId(null);
        if (master.getCategoryId() != null && !master.getCategoryId().equals(current.getCategoryId()))
        {
            requireCategoryEnabled(master.getCategoryId());
        }
        OptimisticLockUtils.checkUpdated(masterMapper.updateById(master),
                "SOP 主档已被他人修改，请刷新后重试");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, String status, Long operatorId)
    {
        if (!SopConstants.MASTER_ACTIVE.equals(status) && !SopConstants.MASTER_DISABLED.equals(status)
                && !SopConstants.MASTER_ARCHIVED.equals(status))
        {
            throw new ServiceException("非法主档状态: " + status);
        }
        SopMaster current = getInfo(id);
        SopMaster patch = new SopMaster();
        patch.setId(current.getId());
        patch.setVersion(current.getVersion());
        patch.setStatus(status);
        OptimisticLockUtils.checkUpdated(masterMapper.updateById(patch),
                "SOP 主档状态已被他人修改，请刷新后重试");
        // 注意：本方法刻意不触碰 sop_version（X10/J06：停用主档≠废止版本）
    }

    private void requireCategoryEnabled(Long categoryId)
    {
        if (categoryId == null)
        {
            throw new ServiceException("分类不能为空");
        }
        SopCategory category = categoryMapper.selectById(categoryId);
        if (category == null)
        {
            throw new ServiceException("分类不存在: " + categoryId);
        }
        if (!SopConstants.ENABLED.equals(category.getStatus()))
        {
            throw new ServiceException("分类已停用，不能挂新 SOP: " + category.getCategoryName());
        }
    }

    private static void requireText(String v, String message)
    {
        if (v == null || v.isBlank())
        {
            throw new ServiceException(message);
        }
    }
}
