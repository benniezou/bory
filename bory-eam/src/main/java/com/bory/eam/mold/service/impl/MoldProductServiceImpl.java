package com.bory.eam.mold.service.impl;

import java.util.Date;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.MoldProduct;
import com.bory.eam.mold.domain.dto.MoldProductDTO;
import com.bory.eam.mold.mapper.MoldMapper;
import com.bory.eam.mold.mapper.MoldProductMapper;
import com.bory.eam.mold.service.IMoldProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模具适用产品服务实现（design §4.2.2）
 * <p>
 * 写操作先锁模具行，把「默认项唯一」「重复组合预检」串行化；
 * 重复组合最后仍由 uk_mold_material_bom（bom_key 生成列）兜底。
 * 默认项规则：新增时已有默认行则拒绝；编辑置默认时同事务先清其他行再置本行。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldProductServiceImpl implements IMoldProductService
{
    @Autowired
    private MoldMapper moldMapper;

    @Autowired
    private MoldProductMapper moldProductMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private MaterialBomMapper materialBomMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertProduct(Long moldId, MoldProductDTO dto, String operator)
    {
        requireMoldForUpdate(moldId);
        int isDefault = normalizeFlag(dto.getIsDefault(), 0, "是否默认");
        int enabled = normalizeFlag(dto.getEnabled(), 1, "是否启用");
        validateDates(dto);
        requireMaterial(dto.getMaterialId());
        validateBomOwnership(dto.getMaterialId(), dto.getBomId());
        requireUniqueCombination(moldId, dto.getMaterialId(), dto.getBomId(), null);
        if (isDefault == 1 && countDefaults(moldId, null) > 0)
        {
            throw new ServiceException("同一模具仅允许一个默认适用产品");
        }

        MoldProduct product = new MoldProduct();
        product.setMoldId(moldId);
        applyDto(product, dto, isDefault, enabled);
        product.setCreateBy(operator);
        product.setUpdateBy(operator);
        try
        {
            moldProductMapper.insert(product);
        }
        catch (DuplicateKeyException e)
        {
            // 预检与 insert 之间有并发窗口：兜住 uk_mold_material_bom 冲突，不泄露 SQL 原文
            throw new ServiceException("该模具已存在相同的物料+BOM 适用配置");
        }
        return product.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProduct(Long moldId, Long id, MoldProductDTO dto, String operator)
    {
        requireMoldForUpdate(moldId);
        requireProduct(moldId, id);
        int isDefault = normalizeFlag(dto.getIsDefault(), 0, "是否默认");
        int enabled = normalizeFlag(dto.getEnabled(), 1, "是否启用");
        validateDates(dto);
        requireMaterial(dto.getMaterialId());
        validateBomOwnership(dto.getMaterialId(), dto.getBomId());
        requireUniqueCombination(moldId, dto.getMaterialId(), dto.getBomId(), id);

        if (isDefault == 1)
        {
            // 切换默认：先清同模具其他行的默认标记，再置本行，保证仅一条 is_default=1
            moldProductMapper.update(null, new LambdaUpdateWrapper<MoldProduct>()
                    .eq(MoldProduct::getMoldId, moldId)
                    .ne(MoldProduct::getId, id)
                    .eq(MoldProduct::getIsDefault, 1)
                    .set(MoldProduct::getIsDefault, 0)
                    .set(MoldProduct::getUpdateBy, operator)
                    .set(MoldProduct::getGmtModified, new Date()));
        }

        LambdaUpdateWrapper<MoldProduct> update = new LambdaUpdateWrapper<MoldProduct>()
                .eq(MoldProduct::getId, id)
                .eq(MoldProduct::getMoldId, moldId)
                .set(MoldProduct::getMaterialId, dto.getMaterialId())
                .set(MoldProduct::getBomId, dto.getBomId())
                .set(MoldProduct::getCavityCount, dto.getCavityCount())
                .set(MoldProduct::getStandardCycleTime, dto.getStandardCycleTime())
                .set(MoldProduct::getStandardOutput, dto.getStandardOutput())
                .set(MoldProduct::getIsDefault, isDefault)
                .set(MoldProduct::getEffectiveDate, dto.getEffectiveDate())
                .set(MoldProduct::getExpiryDate, dto.getExpiryDate())
                .set(MoldProduct::getEnabled, enabled)
                .set(MoldProduct::getRemark, dto.getRemark())
                .set(MoldProduct::getUpdateBy, operator)
                .set(MoldProduct::getGmtModified, new Date());
        try
        {
            if (moldProductMapper.update(null, update) <= 0)
            {
                throw new ServiceException("适用产品不存在或已删除：" + id);
            }
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该模具已存在相同的物料+BOM 适用配置");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProduct(Long moldId, Long id)
    {
        int rows = moldProductMapper.delete(new LambdaQueryWrapper<MoldProduct>()
                .eq(MoldProduct::getMoldId, moldId)
                .eq(MoldProduct::getId, id));
        if (rows <= 0)
        {
            throw new ServiceException("适用产品不存在或已删除：" + id);
        }
    }

    private void applyDto(MoldProduct product, MoldProductDTO dto, int isDefault, int enabled)
    {
        product.setMaterialId(dto.getMaterialId());
        product.setBomId(dto.getBomId());
        product.setCavityCount(dto.getCavityCount());
        product.setStandardCycleTime(dto.getStandardCycleTime());
        product.setStandardOutput(dto.getStandardOutput());
        product.setIsDefault(isDefault);
        product.setEffectiveDate(dto.getEffectiveDate());
        product.setExpiryDate(dto.getExpiryDate());
        product.setEnabled(enabled);
        product.setRemark(dto.getRemark());
    }

    /** 写前锁模具行：默认项唯一与重复组合预检在锁内串行 */
    private void requireMoldForUpdate(Long moldId)
    {
        Mold mold = moldId == null ? null : moldMapper.selectByIdForUpdate(moldId);
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + moldId);
        }
    }

    private MoldProduct requireProduct(Long moldId, Long id)
    {
        MoldProduct product = id == null ? null : moldProductMapper.selectById(id);
        if (product == null || !Objects.equals(product.getMoldId(), moldId))
        {
            throw new ServiceException("适用产品不存在或已删除：" + id);
        }
        return product;
    }

    private void requireMaterial(Long materialId)
    {
        Material material = materialId == null ? null : materialMapper.selectById(materialId);
        if (material == null)
        {
            throw new ServiceException("适用物料不存在或已删除：" + materialId);
        }
    }

    /** BOM 可空；非空时必须在 material_bom 存在且 parent_material_id 指向所选物料 */
    private void validateBomOwnership(Long materialId, Long bomId)
    {
        if (bomId == null)
        {
            return;
        }
        MaterialBom bom = materialBomMapper.selectById(bomId);
        if (bom == null)
        {
            throw new ServiceException("BOM不存在或已删除：" + bomId);
        }
        if (!Objects.equals(bom.getParentMaterialId(), materialId))
        {
            throw new ServiceException("BOM 不属于所选物料：" + bom.getBomNo());
        }
    }

    /** 同模具 + 物料 + BOM 唯一；bom_id 为空时按 IS NULL 判重，与库端 bom_key 口径一致 */
    private void requireUniqueCombination(Long moldId, Long materialId, Long bomId, Long excludeId)
    {
        LambdaQueryWrapper<MoldProduct> wrapper = new LambdaQueryWrapper<MoldProduct>()
                .eq(MoldProduct::getMoldId, moldId)
                .eq(MoldProduct::getMaterialId, materialId);
        if (bomId == null)
        {
            wrapper.isNull(MoldProduct::getBomId);
        }
        else
        {
            wrapper.eq(MoldProduct::getBomId, bomId);
        }
        if (excludeId != null)
        {
            wrapper.ne(MoldProduct::getId, excludeId);
        }
        if (moldProductMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("该模具已存在相同的物料+BOM 适用配置");
        }
    }

    private long countDefaults(Long moldId, Long excludeId)
    {
        LambdaQueryWrapper<MoldProduct> wrapper = new LambdaQueryWrapper<MoldProduct>()
                .eq(MoldProduct::getMoldId, moldId)
                .eq(MoldProduct::getIsDefault, 1);
        if (excludeId != null)
        {
            wrapper.ne(MoldProduct::getId, excludeId);
        }
        return moldProductMapper.selectCount(wrapper);
    }

    private static void validateDates(MoldProductDTO dto)
    {
        if (dto.getEffectiveDate() != null && dto.getExpiryDate() != null
                && dto.getExpiryDate().isBefore(dto.getEffectiveDate()))
        {
            throw new ServiceException("失效日期不能早于生效日期");
        }
    }

    private static int normalizeFlag(Integer value, int defaultValue, String label)
    {
        if (value == null)
        {
            return defaultValue;
        }
        if (value != 0 && value != 1)
        {
            throw new ServiceException(label + "只能为 0 或 1");
        }
        return value;
    }
}
