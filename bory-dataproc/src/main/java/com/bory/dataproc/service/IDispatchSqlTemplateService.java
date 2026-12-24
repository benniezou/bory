package com.bory.dataproc.service;

import com.bory.dataproc.domain.DispatchSqlTemplate;

import java.util.List;

/**
 * SQL模板Service接口
 *
 * @author bory
 */
public interface IDispatchSqlTemplateService
{
    List<DispatchSqlTemplate> selectSqlTemplateList(DispatchSqlTemplate template);
    DispatchSqlTemplate selectSqlTemplateById(Long id);
    int insertSqlTemplate(DispatchSqlTemplate template);
    int updateSqlTemplate(DispatchSqlTemplate template);
    int deleteSqlTemplateByIds(Long[] ids);
    List<String> selectCategories();
}
