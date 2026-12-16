package com.bory.gad.site.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.site.domain.SiteChangeLog;
import com.bory.gad.site.domain.SiteUsage;
import com.bory.gad.site.domain.dto.SiteFormDTO;
import com.bory.gad.site.domain.dto.SiteMoveDTO;
import com.bory.gad.site.domain.dto.SiteUsageDTO;
import com.bory.gad.site.domain.vo.SiteExcelVO;
import com.bory.gad.site.domain.vo.SiteTreeVO;

/**
 * 公司地点库Service接口
 * <p>
 * 树形维护（新增/编辑/移动/启停/删除）、多用途配置与不可变审计日志。
 * 操作人统一由实现类从登录态取，Controller 不再透传。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface ISiteService
{
    /** 查询地点树（keyword 匹配编码/名称，命中节点保留全部祖先） */
    List<SiteTreeVO> selectSiteTree(String keyword, String usageCode, String status);

    /** 查询地点详情（含用途配置） */
    SiteTreeVO selectSiteDetail(Long id);

    /** 新增地点（编码唯一，物化路径依赖自增主键回填） */
    Long insertSite(SiteFormDTO dto);

    /** 修改地点（编码不可变更；状态变更走父子守卫） */
    void updateSite(Long id, SiteFormDTO dto);

    /** 移动树节点（重算当前节点与全部子孙的路径/层级） */
    void moveSiteNode(SiteMoveDTO dto);

    /** 启用/停用（停用前必须无启用中的下级；启用前上级必须启用） */
    void changeSiteStatus(Long id, String status, String reason);

    /** 删除地点（存在下级时拒绝；用途配置一并逻辑删除） */
    void deleteSite(Long id, String reason);

    /** 查询地点用途配置 */
    List<SiteUsage> selectSiteUsages(Long siteId);

    /** 保存用途配置（整体重建，必须且只能有一个主要用途） */
    void saveSiteUsages(Long siteId, List<SiteUsageDTO> usages);

    /** 分页查询变更审计日志 */
    IPage<SiteChangeLog> selectSiteChangeLogs(Long siteId, Page<SiteChangeLog> page);

    /** 统一地点选择器（供仓库、设备、生产、消防、办公等模块复用） */
    List<SiteTreeVO> selectSelectableSites(String usageCode, Boolean onlyEnabled, String keyword, Long parentId);

    /** 查询导出用扁平列表（树先序，父节点先于子节点；parentCode 用于导入回写上级关系） */
    List<SiteExcelVO> selectSiteExportList(String keyword, String usageCode, String status);

    /** Excel 批量导入（逐行事务；上级按编码解析并支持文件中前后乱序），返回导入结果摘要 */
    String importSite(List<SiteExcelVO> list, boolean updateSupport);
}
