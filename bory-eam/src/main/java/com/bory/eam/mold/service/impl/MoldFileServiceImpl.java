package com.bory.eam.mold.service.impl;

import java.util.Date;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.MoldFile;
import com.bory.eam.mold.domain.dto.MoldFileDTO;
import com.bory.eam.mold.mapper.MoldFileMapper;
import com.bory.eam.mold.mapper.MoldMapper;
import com.bory.eam.mold.service.IMoldFileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模具附件服务实现（design §4.2.3）
 * <p>
 * 只落元数据（文件本体由 /common/upload 存储）；物理删除；
 * create_by/create_time 由服务端写入，不受前端入参影响。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldFileServiceImpl implements IMoldFileService
{
    /** 附件分类（design §4.2.3，可空） */
    private static final Set<String> ALLOWED_CATEGORIES = Set.of("DRAWING", "PHOTO", "MANUAL", "OTHER");

    @Autowired
    private MoldMapper moldMapper;

    @Autowired
    private MoldFileMapper moldFileMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertFile(Long moldId, MoldFileDTO dto, String operator)
    {
        Mold mold = moldId == null ? null : moldMapper.selectByIdForUpdate(moldId);
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + moldId);
        }
        String fileCategory = normalizeCategory(dto.getFileCategory());

        MoldFile file = new MoldFile();
        file.setMoldId(moldId);
        file.setFileName(dto.getFileName().trim());
        file.setFileUrl(dto.getFileUrl().trim());
        file.setFileType(dto.getFileType());
        file.setFileCategory(fileCategory);
        file.setFileSize(dto.getFileSize());
        file.setVersionNo(dto.getVersionNo());
        file.setRemark(dto.getRemark());
        file.setCreateBy(operator);
        file.setCreateTime(new Date());
        moldFileMapper.insert(file);
        return file.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteFile(Long moldId, Long id)
    {
        int rows = moldFileMapper.delete(new LambdaQueryWrapper<MoldFile>()
                .eq(MoldFile::getMoldId, moldId)
                .eq(MoldFile::getId, id));
        if (rows <= 0)
        {
            throw new ServiceException("附件不存在或已删除：" + id);
        }
    }

    private static String normalizeCategory(String fileCategory)
    {
        if (StringUtils.isEmpty(fileCategory))
        {
            return null;
        }
        String normalized = fileCategory.trim();
        if (!ALLOWED_CATEGORIES.contains(normalized))
        {
            throw new ServiceException("附件分类只能为 DRAWING/PHOTO/MANUAL/OTHER：" + fileCategory);
        }
        return normalized;
    }
}
