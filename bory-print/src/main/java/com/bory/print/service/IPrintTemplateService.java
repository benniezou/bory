package com.bory.print.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.print.domain.PrintTemplate;

/**
 * 打印模板 服务层
 *
 * <p>受控文件流转：新增/修改/删除只作用于草稿；批准后冻结，改版走 copyVersion 生成新草稿；
 * 同一编码同时最多一个草稿、一个已批准版本。</p>
 *
 * @author bory
 */
public interface IPrintTemplateService
{
    /**
     * 分页查询模板
     */
    IPage<PrintTemplate> selectTemplatePage(Page<PrintTemplate> page, PrintTemplate query);

    /**
     * 模板详情
     */
    PrintTemplate selectTemplateById(Long id);

    /**
     * 当前生效（已批准）的模板
     */
    PrintTemplate selectActiveTemplate(String templateCode);

    /**
     * 按业务类型取当前已批准模板（同业务类型存在多份时取最新版本）
     */
    PrintTemplate selectActiveTemplateByBizType(String bizType);

    /**
     * 新增草稿（版本号自动取同编码最大值+1）
     */
    int createDraft(PrintTemplate template);

    /**
     * 修改草稿（编码/版本不可改）
     */
    int updateDraft(PrintTemplate template);

    /**
     * 删除草稿（批量）
     */
    int deleteDraft(Long[] ids);

    /**
     * 批准草稿：同编码旧批准版自动作废
     */
    int approve(Long id);

    /**
     * 以指定版本为底稿复制出新草稿
     */
    PrintTemplate copyVersion(Long id);
}
