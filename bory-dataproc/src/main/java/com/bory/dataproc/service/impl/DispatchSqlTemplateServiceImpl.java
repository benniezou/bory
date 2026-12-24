package com.bory.dataproc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchSqlTemplate;
import com.bory.dataproc.mapper.DispatchSqlTemplateMapper;
import com.bory.dataproc.service.IDispatchSqlTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * SQL模板Service实现
 *
 * @author bory
 */
@Service
public class DispatchSqlTemplateServiceImpl implements IDispatchSqlTemplateService
{
    @Autowired
    private DispatchSqlTemplateMapper sqlTemplateMapper;

    @Override
    public List<DispatchSqlTemplate> selectSqlTemplateList(DispatchSqlTemplate template)
    {
        LambdaQueryWrapper<DispatchSqlTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(template.getName()), DispatchSqlTemplate::getName, template.getName())
               .eq(StringUtils.isNotEmpty(template.getCategory()), DispatchSqlTemplate::getCategory, template.getCategory())
               .eq(StringUtils.isNotEmpty(template.getSourceName()), DispatchSqlTemplate::getSourceName, template.getSourceName())
               .orderByAsc(DispatchSqlTemplate::getSortOrder)
               .orderByDesc(DispatchSqlTemplate::getGmtCreate);
        return sqlTemplateMapper.selectList(wrapper);
    }

    @Override
    public DispatchSqlTemplate selectSqlTemplateById(Long id)
    {
        return sqlTemplateMapper.selectById(id);
    }

    @Override
    public int insertSqlTemplate(DispatchSqlTemplate template)
    {
        return sqlTemplateMapper.insert(template);
    }

    @Override
    public int updateSqlTemplate(DispatchSqlTemplate template)
    {
        return sqlTemplateMapper.updateById(template);
    }

    @Override
    public int deleteSqlTemplateByIds(Long[] ids)
    {
        return sqlTemplateMapper.deleteByIds(List.of(ids));
    }

    @Override
    public List<String> selectCategories()
    {
        LambdaQueryWrapper<DispatchSqlTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(DispatchSqlTemplate::getCategory)
               .isNotNull(DispatchSqlTemplate::getCategory)
               .ne(DispatchSqlTemplate::getCategory, "");
        return sqlTemplateMapper.selectList(wrapper).stream()
                .map(DispatchSqlTemplate::getCategory)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }
}
