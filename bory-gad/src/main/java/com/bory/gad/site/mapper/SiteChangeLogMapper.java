package com.bory.gad.site.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.site.domain.SiteChangeLog;

/**
 * 地点变更审计日志Mapper接口
 * <p>
 * 只允许 insert / select：Service 层不调用任何 update/delete 方法，
 * 库层另有 BEFORE UPDATE / BEFORE DELETE 触发器兜底。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface SiteChangeLogMapper extends BaseMapper<SiteChangeLog>
{
    /**
     * 分页查询地点变更日志。
     * <p>
     * MP 的 MybatisMapperMethod 只在「方法返回 IPage」时回填 records，
     * 直接调 selectPage 会被静态闸门 R29 判为未声明的分页方法，故独立声明并显式回填。
     * </p>
     */
    default IPage<SiteChangeLog> selectLogPage(IPage<SiteChangeLog> page, Wrapper<SiteChangeLog> queryWrapper)
    {
        page.setRecords(selectList(page, queryWrapper));
        return page;
    }
}
