package com.bory.print.service.impl;

import java.util.Date;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.print.domain.PrintTemplate;
import com.bory.print.mapper.PrintTemplateMapper;
import com.bory.print.service.IPrintTemplateService;

/**
 * 打印模板 服务实现
 *
 * @author bory
 */
@Service
public class PrintTemplateServiceImpl implements IPrintTemplateService
{
    @Autowired
    private PrintTemplateMapper printTemplateMapper;

    @Override
    public IPage<PrintTemplate> selectTemplatePage(Page<PrintTemplate> page, PrintTemplate query)
    {
        LambdaQueryWrapper<PrintTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(query.getTemplateCode()), PrintTemplate::getTemplateCode, query.getTemplateCode());
        wrapper.like(StringUtils.isNotEmpty(query.getTemplateName()), PrintTemplate::getTemplateName, query.getTemplateName());
        wrapper.eq(StringUtils.isNotEmpty(query.getBizType()), PrintTemplate::getBizType, query.getBizType());
        wrapper.eq(StringUtils.isNotEmpty(query.getStat()), PrintTemplate::getStat, query.getStat());
        wrapper.orderByAsc(PrintTemplate::getTemplateCode).orderByDesc(PrintTemplate::getVersion);
        return printTemplateMapper.selectPage(page, wrapper);
    }

    @Override
    public PrintTemplate selectTemplateById(Long id)
    {
        return printTemplateMapper.selectById(id);
    }

    @Override
    public PrintTemplate selectActiveTemplate(String templateCode)
    {
        LambdaQueryWrapper<PrintTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintTemplate::getTemplateCode, templateCode)
                .eq(PrintTemplate::getStat, PrintTemplate.STAT_APPROVED)
                .orderByDesc(PrintTemplate::getVersion)
                .last("LIMIT 1");
        return printTemplateMapper.selectOne(wrapper);
    }

    @Override
    public PrintTemplate selectActiveTemplateByBizType(String bizType)
    {
        if (StringUtils.isEmpty(bizType))
        {
            return null;
        }
        LambdaQueryWrapper<PrintTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintTemplate::getBizType, bizType)
                .eq(PrintTemplate::getStat, PrintTemplate.STAT_APPROVED)
                .orderByDesc(PrintTemplate::getVersion)
                .orderByDesc(PrintTemplate::getGmtModified)
                .last("LIMIT 1");
        return printTemplateMapper.selectOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int createDraft(PrintTemplate template)
    {
        validate(template);
        template.setTemplateCode(template.getTemplateCode().trim());
        ensureNoDraft(template.getTemplateCode(), null);
        template.setId(null);
        template.setTemplateType(PrintTemplate.normalizeType(template.getTemplateType()));
        template.setVersion(nextVersion(template.getTemplateCode()));
        template.setSourceId(null);
        template.setStat(PrintTemplate.STAT_DRAFT);
        template.setApprovedBy(null);
        template.setApproveTime(null);
        template.setDelFlag(0);
        template.setCreateBy(SecurityUtils.getUsername());
        template.setUpdateBy(SecurityUtils.getUsername());
        return printTemplateMapper.insert(template);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDraft(PrintTemplate template)
    {
        PrintTemplate draft = requireDraft(template.getId());
        if (StringUtils.isNotEmpty(template.getTemplateCode())
                && !template.getTemplateCode().trim().equals(draft.getTemplateCode()))
        {
            throw new ServiceException("模板编码不可修改，改版请使用「复制新版本」");
        }
        // 编辑通道整体覆盖字段：null=未修改（updateById 跳过），显式空白值落库前拦截
        if (template.getTemplateName() != null)
        {
            requireNotEmpty(template.getTemplateName(), "模板名称不能为空");
        }
        if (template.getBizType() != null)
        {
            requireNotEmpty(template.getBizType(), "业务类型不能为空");
        }
        draft.setTemplateName(template.getTemplateName());
        draft.setBizType(template.getBizType());
        draft.setTemplateType(PrintTemplate.normalizeType(template.getTemplateType()));
        draft.setPaperSize(template.getPaperSize());
        draft.setWidthMm(template.getWidthMm());
        draft.setHeightMm(template.getHeightMm());
        draft.setHtmlContent(template.getHtmlContent());
        draft.setDesignJson(template.getDesignJson());
        draft.setEffectiveDate(template.getEffectiveDate());
        draft.setRemark(template.getRemark());
        touch(draft);
        return printTemplateMapper.updateById(draft);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteDraft(Long[] ids)
    {
        int rows = 0;
        for (Long id : ids)
        {
            requireDraft(id);
            rows += printTemplateMapper.deleteById(id);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int approve(Long id)
    {
        PrintTemplate draft = requireDraft(id);
        // 存量草稿兜底：空名称/空业务类型不得流入已批准版本
        requireNotEmpty(draft.getTemplateName(), "模板名称不能为空");
        requireNotEmpty(draft.getBizType(), "业务类型不能为空");
        LambdaUpdateWrapper<PrintTemplate> obsolete = new LambdaUpdateWrapper<>();
        obsolete.eq(PrintTemplate::getTemplateCode, draft.getTemplateCode())
                .eq(PrintTemplate::getStat, PrintTemplate.STAT_APPROVED)
                .set(PrintTemplate::getStat, PrintTemplate.STAT_OBSOLETE)
                .set(PrintTemplate::getUpdateBy, SecurityUtils.getUsername())
                .set(PrintTemplate::getGmtModified, new Date());
        printTemplateMapper.update(null, obsolete);

        draft.setStat(PrintTemplate.STAT_APPROVED);
        draft.setApprovedBy(SecurityUtils.getUserId());
        draft.setApproveTime(new Date());
        if (draft.getEffectiveDate() == null)
        {
            draft.setEffectiveDate(new Date());
        }
        touch(draft);
        return printTemplateMapper.updateById(draft);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrintTemplate copyVersion(Long id)
    {
        PrintTemplate source = requireTemplate(id);
        ensureNoDraft(source.getTemplateCode(), null);
        PrintTemplate draft = new PrintTemplate();
        draft.setTemplateCode(source.getTemplateCode());
        draft.setTemplateName(source.getTemplateName());
        draft.setBizType(source.getBizType());
        draft.setTemplateType(PrintTemplate.normalizeType(source.getTemplateType()));
        draft.setPaperSize(source.getPaperSize());
        draft.setWidthMm(source.getWidthMm());
        draft.setHeightMm(source.getHeightMm());
        draft.setHtmlContent(source.getHtmlContent());
        draft.setDesignJson(source.getDesignJson());
        draft.setVersion(nextVersion(source.getTemplateCode()));
        draft.setSourceId(source.getId());
        draft.setStat(PrintTemplate.STAT_DRAFT);
        draft.setDelFlag(0);
        draft.setCreateBy(SecurityUtils.getUsername());
        draft.setUpdateBy(SecurityUtils.getUsername());
        printTemplateMapper.insert(draft);
        return draft;
    }

    private void validate(PrintTemplate template)
    {
        if (template == null || StringUtils.isEmpty(template.getTemplateCode()))
        {
            throw new ServiceException("模板编码不能为空");
        }
        requireNotEmpty(template.getTemplateName(), "模板名称不能为空");
        requireNotEmpty(template.getBizType(), "业务类型不能为空");
    }

    private void requireNotEmpty(String value, String message)
    {
        if (StringUtils.isEmpty(value))
        {
            throw new ServiceException(message);
        }
    }

    /**
     * 同一编码同时只允许一个草稿，否则版本链会分叉
     */
    private void ensureNoDraft(String templateCode, Long excludeId)
    {
        LambdaQueryWrapper<PrintTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintTemplate::getTemplateCode, templateCode)
                .eq(PrintTemplate::getStat, PrintTemplate.STAT_DRAFT);
        if (excludeId != null)
        {
            wrapper.ne(PrintTemplate::getId, excludeId);
        }
        if (printTemplateMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("模板编码「" + templateCode + "」已存在草稿，请先编辑或删除该草稿");
        }
    }

    private int nextVersion(String templateCode)
    {
        LambdaQueryWrapper<PrintTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintTemplate::getTemplateCode, templateCode)
                .orderByDesc(PrintTemplate::getVersion)
                .last("LIMIT 1");
        PrintTemplate latest = printTemplateMapper.selectOne(wrapper);
        return latest == null ? 1 : latest.getVersion() + 1;
    }

    private PrintTemplate requireTemplate(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("模板ID不能为空");
        }
        PrintTemplate template = printTemplateMapper.selectById(id);
        if (template == null)
        {
            throw new ServiceException("打印模板不存在或已删除");
        }
        return template;
    }

    private PrintTemplate requireDraft(Long id)
    {
        PrintTemplate template = requireTemplate(id);
        if (!PrintTemplate.STAT_DRAFT.equals(template.getStat()))
        {
            throw new ServiceException("仅草稿状态的模板可修改/删除/批准");
        }
        return template;
    }

    private void touch(PrintTemplate template)
    {
        template.setUpdateBy(SecurityUtils.getUsername());
        template.setGmtModified(new Date());
    }
}
