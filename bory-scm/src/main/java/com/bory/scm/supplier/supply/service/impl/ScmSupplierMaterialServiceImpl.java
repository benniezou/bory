package com.bory.scm.supplier.supply.service.impl;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.supply.constants.ScmSupplierSupplyConstants;
import com.bory.scm.supplier.supply.domain.ScmSupplierMaterial;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialQuery;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialSaveRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialUpdateRequest;
import com.bory.scm.supplier.supply.mapper.ScmReferenceQueryMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierMaterialMapper;
import com.bory.scm.supplier.supply.service.IScmSupplierMaterialService;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.MaterialVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScmSupplierMaterialServiceImpl implements IScmSupplierMaterialService
{
    private final ScmSupplierMaterialMapper materialMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmReferenceQueryMapper referenceQueryMapper;
    private final ScmNumberService numberService;

    public ScmSupplierMaterialServiceImpl(ScmSupplierMaterialMapper materialMapper,
            ScmSupplierMapper supplierMapper, ScmReferenceQueryMapper referenceQueryMapper,
            ScmNumberService numberService)
    {
        this.materialMapper = materialMapper;
        this.supplierMapper = supplierMapper;
        this.referenceQueryMapper = referenceQueryMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<MaterialVO> pageMaterials(Page<ScmSupplierMaterial> page, MaterialQuery query)
    {
        LambdaQueryWrapper<ScmSupplierMaterial> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierMaterial::getSupplierMaterialCode, keyword)
                        .or().like(ScmSupplierMaterial::getRemark, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierMaterial::getSupplierId, query.getSupplierId());
            }
            if (query.getMaterialId() != null)
            {
                wrapper.eq(ScmSupplierMaterial::getMaterialId, query.getMaterialId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getCooperationStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierMaterial::getCooperationStatus,
                        ScmSupplierSupplyConstants.requireMaterialStatus(status));
            }
            String type = ScmSupplierConstants.upperOrNull(query.getCooperationType());
            if (type != null)
            {
                wrapper.eq(ScmSupplierMaterial::getCooperationType,
                        ScmSupplierSupplyConstants.requireCooperationType(type));
            }
        }
        wrapper.orderByDesc(ScmSupplierMaterial::getCreatedAt).orderByDesc(ScmSupplierMaterial::getId);
        return materialMapper.selectPage(page, wrapper).convert(MaterialVO::from);
    }

    @Override
    public MaterialVO materialDetail(Long materialId)
    {
        return MaterialVO.from(requireMaterial(materialId));
    }

    @Override
    @Transactional
    public MaterialVO createMaterial(MaterialSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("供应商物料合作请求不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(request.supplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierConstants.ADMISSION_APPROVED.equals(supplier.getAdmissionStatus()))
        {
            throw new ServiceException("供应商准入未通过，不能建立物料合作关系");
        }
        if (ScmSupplierConstants.COOPERATION_TERMINATED.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商合作已终止，不能建立物料合作关系");
        }
        String cooperationType = ScmSupplierSupplyConstants.requireCooperationType(
                ScmSupplierConstants.upperOrNull(request.cooperationType()));
        if (referenceQueryMapper.countUsableMaterial(request.materialId()) <= 0)
        {
            throw new ServiceException("物料不存在或已停用");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierMaterial material = new ScmSupplierMaterial();
        material.setId(IdWorker.getId());
        material.setSupplierMaterialCode(numberService.next(
                ScmSupplierSupplyConstants.NUMBER_RULE_MATERIAL, material.getId()));
        material.setSupplierId(request.supplierId());
        material.setMaterialId(request.materialId());
        material.setCooperationType(cooperationType);
        material.setCooperationStatus(ScmSupplierSupplyConstants.MATERIAL_STATUS_PENDING);
        material.setRemark(ScmSupplierConstants.trimToNull(request.remark()));
        material.setCreatedAt(now);
        material.setUpdatedAt(now);
        try
        {
            materialMapper.insert(material);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该供应商与物料已存在合作关系", HttpStatus.CONFLICT);
        }
        return MaterialVO.from(material);
    }

    @Override
    @Transactional
    public MaterialVO updateMaterial(Long materialId, MaterialUpdateRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("供应商物料合作请求不能为空");
        }
        ScmSupplierMaterial material = requireMaterialForUpdate(materialId);
        if (ScmSupplierSupplyConstants.MATERIAL_STATUS_TERMINATED.equals(material.getCooperationStatus()))
        {
            throw new ServiceException("已终止的供应商物料合作关系不允许修改");
        }
        material.setCooperationType(ScmSupplierSupplyConstants.requireCooperationType(
                ScmSupplierConstants.upperOrNull(request.cooperationType())));
        material.setRemark(ScmSupplierConstants.trimToNull(request.remark()));
        material.setUpdatedAt(LocalDateTime.now());
        materialMapper.updateById(material);
        return MaterialVO.from(material);
    }

    @Override
    @Transactional
    public MaterialVO activateMaterial(Long materialId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierMaterial material = requireMaterialForUpdate(materialId);
        if (ScmSupplierSupplyConstants.MATERIAL_STATUS_TERMINATED.equals(material.getCooperationStatus()))
        {
            throw new ServiceException("已终止的供应商物料合作关系不允许恢复");
        }
        ScmSupplierSupplyConstants.validateMaterialTransition(material.getCooperationStatus(),
                ScmSupplierSupplyConstants.MATERIAL_STATUS_ACTIVE);
        LocalDateTime now = LocalDateTime.now();
        material.setCooperationStatus(ScmSupplierSupplyConstants.MATERIAL_STATUS_ACTIVE);
        if (material.getFirstCooperationAt() == null)
        {
            material.setFirstCooperationAt(now);
        }
        material.setLastCooperationAt(now);
        material.setUpdatedAt(now);
        materialMapper.updateById(material);
        return MaterialVO.from(material);
    }

    @Override
    @Transactional
    public MaterialVO suspendMaterial(Long materialId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierMaterial material = requireMaterialForUpdate(materialId);
        if (!ScmSupplierSupplyConstants.MATERIAL_STATUS_ACTIVE.equals(material.getCooperationStatus()))
        {
            throw new ServiceException("仅合作中的供应商物料关系允许暂停");
        }
        ScmSupplierSupplyConstants.validateMaterialTransition(material.getCooperationStatus(),
                ScmSupplierSupplyConstants.MATERIAL_STATUS_SUSPENDED);
        material.setCooperationStatus(ScmSupplierSupplyConstants.MATERIAL_STATUS_SUSPENDED);
        material.setUpdatedAt(LocalDateTime.now());
        materialMapper.updateById(material);
        return MaterialVO.from(material);
    }

    @Override
    @Transactional
    public MaterialVO terminateMaterial(Long materialId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierMaterial material = requireMaterialForUpdate(materialId);
        if (ScmSupplierSupplyConstants.MATERIAL_STATUS_TERMINATED.equals(material.getCooperationStatus()))
        {
            return MaterialVO.from(material);
        }
        ScmSupplierSupplyConstants.validateMaterialTransition(material.getCooperationStatus(),
                ScmSupplierSupplyConstants.MATERIAL_STATUS_TERMINATED);
        material.setCooperationStatus(ScmSupplierSupplyConstants.MATERIAL_STATUS_TERMINATED);
        material.setUpdatedAt(LocalDateTime.now());
        materialMapper.updateById(material);
        return MaterialVO.from(material);
    }

    private ScmSupplierMaterial requireMaterial(Long materialId)
    {
        ScmSupplierMaterial material = materialMapper.selectById(materialId);
        if (material == null)
        {
            throw new ServiceException("供应商物料合作关系不存在", HttpStatus.NOT_FOUND);
        }
        return material;
    }

    private ScmSupplierMaterial requireMaterialForUpdate(Long materialId)
    {
        ScmSupplierMaterial material = materialMapper.selectByIdForUpdate(materialId);
        if (material == null)
        {
            throw new ServiceException("供应商物料合作关系不存在", HttpStatus.NOT_FOUND);
        }
        return material;
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
