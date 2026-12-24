package com.bory.material.service.impl;

import java.io.File;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialDrawing;
import com.bory.material.mapper.MaterialDrawingMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.IMaterialDrawingService;
import com.bory.material.service.MaterialDrawingStorage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 物料图纸档案Service业务层处理
 * <p>
 * 版本模型：同一 (material_id, drawing_no) 下允许多个 drawing_version，is_current=1
 * 的版本是当前生效版本，同组内互斥，由 {@link #clearCurrent} 保证。
 * 上传默认落草稿；显式勾选「当前版本」时自动置生效并取消同组其它当前标记。
 * 删除为逻辑删除，物理文件保留：图纸属于质量追溯证据，不做物理清除。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialDrawingServiceImpl extends ServiceImpl<MaterialDrawingMapper, MaterialDrawing>
        implements IMaterialDrawingService
{
    /** 当前版本标志：是 */
    private static final String CURRENT_YES = "1";

    /** 当前版本标志：否 */
    private static final String CURRENT_NO = "0";

    /** 图纸类型白名单（部分更新不触发 bean @Valid，服务层兜底） */
    private static final Set<String> DRAWING_TYPES = Set.of("1", "2", "3", "4");

    /** 图纸状态：草稿 */
    private static final String STATUS_DRAFT = "0";

    /** 图纸状态：生效 */
    private static final String STATUS_EFFECTIVE = "1";

    /** 图纸状态：已作废/归档 */
    private static final String STATUS_OBSOLETE = "2";

    /** 默认图纸类型：二维工程图 */
    private static final String DEFAULT_TYPE_2D = "1";

    /** 默认图纸版本 */
    private static final String DEFAULT_VERSION = "A0";

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private MaterialDrawingStorage drawingStorage;

    @Override
    public List<MaterialDrawing> selectDrawingList(MaterialDrawing query)
    {
        return baseMapper.selectList(buildQuery(query));
    }

    @Override
    public IPage<MaterialDrawing> selectDrawingPage(Page<MaterialDrawing> page, MaterialDrawing query)
    {
        return baseMapper.selectPage(page, buildQuery(query));
    }

    /** 图纸列表查询条件：按物料/编号/名称/类型/状态过滤，当前版本优先 */
    private LambdaQueryWrapper<MaterialDrawing> buildQuery(MaterialDrawing query)
    {
        MaterialDrawing q = query == null ? new MaterialDrawing() : query;
        return new LambdaQueryWrapper<MaterialDrawing>()
                .eq(q.getMaterialId() != null, MaterialDrawing::getMaterialId, q.getMaterialId())
                .like(StringUtils.isNotEmpty(q.getDrawingNo()), MaterialDrawing::getDrawingNo, q.getDrawingNo())
                .like(StringUtils.isNotEmpty(q.getDrawingName()), MaterialDrawing::getDrawingName, q.getDrawingName())
                .eq(StringUtils.isNotEmpty(q.getDrawingType()), MaterialDrawing::getDrawingType, q.getDrawingType())
                .eq(StringUtils.isNotEmpty(q.getStatus()), MaterialDrawing::getStatus, q.getStatus())
                .orderByAsc(MaterialDrawing::getDrawingNo)
                .orderByDesc(MaterialDrawing::getIsCurrent)
                .orderByDesc(MaterialDrawing::getGmtCreate);
    }

    @Override
    public MaterialDrawing selectDrawingById(Long id)
    {
        return baseMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MaterialDrawing uploadDrawing(MaterialDrawing drawing, MultipartFile file)
    {
        if (drawing == null || drawing.getMaterialId() == null)
        {
            throw new ServiceException("物料ID不能为空");
        }
        Material material = materialMapper.selectById(drawing.getMaterialId());
        if (material == null)
        {
            throw new ServiceException("物料不存在或已删除，不能上传图纸");
        }
        applyDefaults(drawing);
        checkVersionUnique(drawing.getMaterialId(), drawing.getDrawingNo(), drawing.getDrawingVersion(), null);

        MaterialDrawingStorage.StoredFile stored = drawingStorage.store(drawing.getMaterialId(), file);
        try
        {
            Long duplicated = baseMapper.selectCount(new LambdaQueryWrapper<MaterialDrawing>()
                    .eq(MaterialDrawing::getMaterialId, drawing.getMaterialId())
                    .eq(MaterialDrawing::getFileMd5, stored.getFileMd5()));
            if (duplicated != null && duplicated > 0)
            {
                throw new ServiceException("该物料已存在相同的图纸文件，请勿重复上传");
            }

            drawing.setId(null);
            drawing.setDelFlag(null);
            drawing.setFileName(stored.getFileName());
            drawing.setFileExt(stored.getFileExt());
            drawing.setFileSize(stored.getFileSize());
            drawing.setFileMd5(stored.getFileMd5());
            drawing.setFileKey(stored.getFileKey());
            drawing.setStorageType(MaterialDrawingStorage.STORAGE_LOCAL);
            drawing.setBucketName(MaterialDrawingStorage.BUCKET_LOCAL);

            if (CURRENT_YES.equals(drawing.getIsCurrent()))
            {
                clearCurrent(drawing.getMaterialId(), drawing.getDrawingNo());
                drawing.setStatus(STATUS_EFFECTIVE);
                if (drawing.getEffectiveDate() == null)
                {
                    drawing.setEffectiveDate(new Date());
                }
            }
            else if (StringUtils.isEmpty(drawing.getStatus()))
            {
                drawing.setStatus(STATUS_DRAFT);
            }
            baseMapper.insert(drawing);
            return drawing;
        }
        catch (RuntimeException e)
        {
            // 入库失败不能留下孤儿文件
            drawingStorage.deleteQuietly(stored.getFileKey());
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDrawing(MaterialDrawing drawing)
    {
        if (drawing == null || drawing.getId() == null)
        {
            throw new ServiceException("图纸ID不能为空");
        }
        MaterialDrawing existing = baseMapper.selectById(drawing.getId());
        if (existing == null)
        {
            throw new ServiceException("图纸不存在或已删除");
        }

        MaterialDrawing update = new MaterialDrawing();
        update.setId(drawing.getId());
        if (drawing.getDrawingName() != null)
        {
            if (StringUtils.isBlank(drawing.getDrawingName()))
            {
                throw new ServiceException("图纸名称不能为空");
            }
            update.setDrawingName(drawing.getDrawingName().trim());
        }
        if (drawing.getDrawingType() != null)
        {
            if (!DRAWING_TYPES.contains(drawing.getDrawingType()))
            {
                throw new ServiceException("图纸类型只能是1（二维工程图）、2（三维模型图）、3（装配图）或4（规格书/检具图）");
            }
            update.setDrawingType(drawing.getDrawingType());
        }
        if (drawing.getDrawingVersion() != null)
        {
            String version = drawing.getDrawingVersion().trim();
            if (StringUtils.isEmpty(version))
            {
                throw new ServiceException("图纸版本不能为空");
            }
            checkVersionUnique(existing.getMaterialId(), existing.getDrawingNo(), version, existing.getId());
            update.setDrawingVersion(version);
        }
        if (drawing.getEffectiveDate() != null)
        {
            update.setEffectiveDate(drawing.getEffectiveDate());
        }
        if (drawing.getRemark() != null)
        {
            update.setRemark(drawing.getRemark());
        }
        if (CURRENT_YES.equals(drawing.getIsCurrent()) && !CURRENT_YES.equals(existing.getIsCurrent()))
        {
            return setCurrent(existing.getId());
        }
        return baseMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int setCurrent(Long id)
    {
        MaterialDrawing existing = baseMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("图纸不存在或已删除");
        }
        if (STATUS_OBSOLETE.equals(existing.getStatus()))
        {
            throw new ServiceException("已作废的图纸不能设为当前版本");
        }
        clearCurrent(existing.getMaterialId(), existing.getDrawingNo());
        MaterialDrawing update = new MaterialDrawing();
        update.setId(id);
        update.setIsCurrent(CURRENT_YES);
        update.setStatus(STATUS_EFFECTIVE);
        if (existing.getEffectiveDate() == null)
        {
            update.setEffectiveDate(new Date());
        }
        return baseMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int obsolete(Long id)
    {
        MaterialDrawing existing = baseMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("图纸不存在或已删除");
        }
        MaterialDrawing update = new MaterialDrawing();
        update.setId(id);
        update.setStatus(STATUS_OBSOLETE);
        update.setIsCurrent(CURRENT_NO);
        return baseMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteDrawingByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        return baseMapper.deleteByIds(Arrays.asList(ids));
    }

    @Override
    public File loadDrawingFile(Long id)
    {
        MaterialDrawing drawing = baseMapper.selectById(id);
        if (drawing == null)
        {
            throw new ServiceException("图纸不存在或已删除");
        }
        return drawingStorage.load(drawing.getStorageType(), drawing.getFileKey());
    }

    /** 上传入参兜底：去空格、补默认类型/版本/当前标志 */
    private void applyDefaults(MaterialDrawing drawing)
    {
        drawing.setDrawingNo(StringUtils.trim(drawing.getDrawingNo()));
        drawing.setDrawingName(StringUtils.trim(drawing.getDrawingName()));
        if (StringUtils.isEmpty(drawing.getDrawingNo()))
        {
            throw new ServiceException("图纸编号不能为空");
        }
        if (StringUtils.isEmpty(drawing.getDrawingName()))
        {
            throw new ServiceException("图纸名称不能为空");
        }
        if (StringUtils.isEmpty(drawing.getDrawingType()))
        {
            drawing.setDrawingType(DEFAULT_TYPE_2D);
        }
        if (StringUtils.isEmpty(drawing.getDrawingVersion()))
        {
            drawing.setDrawingVersion(DEFAULT_VERSION);
        }
        else
        {
            drawing.setDrawingVersion(drawing.getDrawingVersion().trim());
        }
        if (StringUtils.isEmpty(drawing.getIsCurrent()))
        {
            drawing.setIsCurrent(CURRENT_NO);
        }
        drawing.setId(null);
    }

    /** 同物料同图纸号同版本只允许一行，对应 uk_mat_drawing_ver */
    private void checkVersionUnique(Long materialId, String drawingNo, String drawingVersion, Long excludeId)
    {
        LambdaQueryWrapper<MaterialDrawing> wrapper = new LambdaQueryWrapper<MaterialDrawing>()
                .eq(MaterialDrawing::getMaterialId, materialId)
                .eq(MaterialDrawing::getDrawingNo, drawingNo)
                .eq(MaterialDrawing::getDrawingVersion, drawingVersion);
        if (excludeId != null)
        {
            wrapper.ne(MaterialDrawing::getId, excludeId);
        }
        Long count = baseMapper.selectCount(wrapper);
        if (count != null && count > 0)
        {
            throw new ServiceException("同一物料下图纸【" + drawingNo + "】的版本【" + drawingVersion + "】已存在");
        }
    }

    /** 取消同物料同图纸号的当前版本标记 */
    private void clearCurrent(Long materialId, String drawingNo)
    {
        MaterialDrawing update = new MaterialDrawing();
        update.setIsCurrent(CURRENT_NO);
        baseMapper.update(update, new LambdaQueryWrapper<MaterialDrawing>()
                .eq(MaterialDrawing::getMaterialId, materialId)
                .eq(MaterialDrawing::getDrawingNo, drawingNo)
                .eq(MaterialDrawing::getIsCurrent, CURRENT_YES));
    }
}
