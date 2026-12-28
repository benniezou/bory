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
import com.bory.print.domain.Template;
import com.bory.print.mapper.TemplateMapper;
import com.bory.print.service.ITemplateService;

/**
 * 打印模板 服务实现
 *
 * @author bory
 */
@Service
public class TemplateServiceImpl implements ITemplateService
{
    @Autowired
    private TemplateMapper printTemplateMapper;

    @Override
    public IPage<Template> selectTemplatePage(Page<Template> page, Template query)
    {
        LambdaQueryWrapper<Template> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(query.getTemplateCode()), Template::getTemplateCode, query.getTemplateCode());
        wrapper.like(StringUtils.isNotEmpty(query.getTemplateName()), Template::getTemplateName, query.getTemplateName());
        wrapper.eq(StringUtils.isNotEmpty(query.getBizType()), Template::getBizType, query.getBizType());
        wrapper.eq(StringUtils.isNotEmpty(query.getStat()), Template::getStat, query.getStat());
        wrapper.orderByAsc(Template::getTemplateCode).orderByDesc(Template::getVersion);
        return printTemplateMapper.selectPage(page, wrapper);
    }

    @Override
    public Template selectTemplateById(Long id)
    {
        return printTemplateMapper.selectById(id);
    }

    @Override
    public Template selectActiveTemplate(String templateCode)
    {
        LambdaQueryWrapper<Template> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Template::getTemplateCode, templateCode)
                .eq(Template::getStat, Template.STAT_APPROVED)
                .orderByDesc(Template::getVersion)
                .last("LIMIT 1");
        return printTemplateMapper.selectOne(wrapper);
    }

    @Override
    public Template selectActiveTemplateByBizType(String bizType)
    {
        if (StringUtils.isEmpty(bizType))
        {
            return null;
        }
        LambdaQueryWrapper<Template> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Template::getBizType, bizType)
                .eq(Template::getStat, Template.STAT_APPROVED)
                .orderByDesc(Template::getVersion)
                .orderByDesc(Template::getGmtModified)
                .last("LIMIT 1");
        return printTemplateMapper.selectOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int createDraft(Template template)
    {
        validate(template);
        template.setTemplateCode(template.getTemplateCode().trim());
        ensureNoDraft(template.getTemplateCode(), null);
        template.setId(null);
        template.setTemplateType(Template.normalizeType(template.getTemplateType()));
        template.setVersion(nextVersion(template.getTemplateCode()));
        template.setSourceId(null);
        template.setStat(Template.STAT_DRAFT);
        template.setApprovedBy(null);
        template.setApproveTime(null);
        template.setDelFlag(0);
        template.setCreateBy(SecurityUtils.getUsername());
        template.setUpdateBy(SecurityUtils.getUsername());
        return printTemplateMapper.insert(template);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDraft(Template template)
    {
        Template draft = requireDraft(template.getId());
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
        draft.setTemplateType(Template.normalizeType(template.getTemplateType()));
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
        Template draft = requireDraft(id);
        // 存量草稿兜底：空名称/空业务类型不得流入已批准版本
        requireNotEmpty(draft.getTemplateName(), "模板名称不能为空");
        requireNotEmpty(draft.getBizType(), "业务类型不能为空");
        if (Template.TYPE_DOCX.equals(Template.normalizeType(draft.getTemplateType())))
        {
            throw new ServiceException("Word(DOCX) 模板渲染引擎尚未接入，暂不允许批准");
        }
        if (StringUtils.isEmpty(draft.getHtmlContent()) || draft.getHtmlContent().trim().isEmpty())
        {
            throw new ServiceException("渲染用 HTML 片段不能为空");
        }
        LambdaUpdateWrapper<Template> obsolete = new LambdaUpdateWrapper<>();
        obsolete.eq(Template::getTemplateCode, draft.getTemplateCode())
                .eq(Template::getStat, Template.STAT_APPROVED)
                .set(Template::getStat, Template.STAT_OBSOLETE)
                .set(Template::getUpdateBy, SecurityUtils.getUsername())
                .set(Template::getGmtModified, new Date());
        printTemplateMapper.update(null, obsolete);

        draft.setStat(Template.STAT_APPROVED);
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
    public Template copyVersion(Long id)
    {
        Template source = requireTemplate(id);
        ensureNoDraft(source.getTemplateCode(), null);
        Template draft = new Template();
        draft.setTemplateCode(source.getTemplateCode());
        draft.setTemplateName(source.getTemplateName());
        draft.setBizType(source.getBizType());
        draft.setTemplateType(Template.normalizeType(source.getTemplateType()));
        draft.setPaperSize(source.getPaperSize());
        draft.setWidthMm(source.getWidthMm());
        draft.setHeightMm(source.getHeightMm());
        draft.setHtmlContent(source.getHtmlContent());
        draft.setDesignJson(source.getDesignJson());
        draft.setVersion(nextVersion(source.getTemplateCode()));
        draft.setSourceId(source.getId());
        draft.setStat(Template.STAT_DRAFT);
        draft.setDelFlag(0);
        draft.setCreateBy(SecurityUtils.getUsername());
        draft.setUpdateBy(SecurityUtils.getUsername());
        printTemplateMapper.insert(draft);
        return draft;
    }

    private void validate(Template template)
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
        LambdaQueryWrapper<Template> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Template::getTemplateCode, templateCode)
                .eq(Template::getStat, Template.STAT_DRAFT);
        if (excludeId != null)
        {
            wrapper.ne(Template::getId, excludeId);
        }
        if (printTemplateMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("模板编码「" + templateCode + "」已存在草稿，请先编辑或删除该草稿");
        }
    }

    private int nextVersion(String templateCode)
    {
        LambdaQueryWrapper<Template> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Template::getTemplateCode, templateCode)
                .orderByDesc(Template::getVersion)
                .last("LIMIT 1");
        Template latest = printTemplateMapper.selectOne(wrapper);
        return latest == null ? 1 : latest.getVersion() + 1;
    }

    private Template requireTemplate(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("模板ID不能为空");
        }
        Template template = printTemplateMapper.selectById(id);
        if (template == null)
        {
            throw new ServiceException("打印模板不存在或已删除");
        }
        return template;
    }

    private Template requireDraft(Long id)
    {
        Template template = requireTemplate(id);
        if (!Template.STAT_DRAFT.equals(template.getStat()))
        {
            throw new ServiceException("仅草稿状态的模板可修改/删除/批准");
        }
        return template;
    }

    private void touch(Template template)
    {
        template.setUpdateBy(SecurityUtils.getUsername());
        template.setGmtModified(new Date());
    }
}
