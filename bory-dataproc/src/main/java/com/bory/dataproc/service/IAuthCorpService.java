package com.bory.dataproc.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dataproc.domain.AuthCorp;

/**
 * 公司信息Service接口
 * <p>
 * 定义公司信息的业务操作方法，包括 CRUD 和选择器查询。
 * 公司作为 Link 模块的顶层实体，删除时不会级联删除下属应用（需手动处理）。
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
public interface IAuthCorpService 
{
    /**
     * 根据ID查询公司信息
     * 
     * @param id 公司主键ID
     * @return 公司信息
     */
    public AuthCorp selectApiCorpById(Long id);

    /**
     * 查询公司信息列表（支持按公司名称模糊查询）
     * 
     * @param corp 查询条件
     * @return 公司信息集合
     */
    public List<AuthCorp> selectApiCorpList(AuthCorp corp);

    /**
     * 分页查询公司信息列表（与不分页共用同一套筛选条件）
     * <p>
     * Page 由 Controller 侧 startPage()/startExport() 构造，LIMIT 与 COUNT 都交给
     * MyBatis-Plus 分页拦截器；BaseController.getDataTable 只接受 IPage，
     * 旧的 List 返回值是 PageHelper 时代的写法。
     * </p>
     *
     * @param page 分页参数（当前页、每页条数、排序）
     * @param corp 查询条件（支持按公司名称模糊查询）
     * @return 分页结果，total 为满足条件的总行数
     */
    public IPage<AuthCorp> selectApiCorpPage(Page<AuthCorp> page, AuthCorp corp);

    /**
     * 新增公司信息
     * 
     * @param corp 公司信息
     * @return 受影响的行数
     */
    public int insertApiCorp(AuthCorp corp);

    /**
     * 修改公司信息
     * 
     * @param corp 公司信息
     * @return 受影响的行数
     */
    public int updateApiCorp(AuthCorp corp);

    /**
     * 批量删除公司信息
     * 
     * @param ids 需要删除的公司主键ID数组
     * @return 受影响的行数
     */
    public int deleteApiCorpByIds(Long[] ids);

    /**
     * 删除单个公司信息
     * 
     * @param id 公司主键ID
     * @return 受影响的行数
     */
    public int deleteApiCorpById(Long id);

    /**
     * 查询公司信息选择器列表（仅返回 id、corpName，用于前端下拉选择）
     *
     * @return 公司信息集合（精简字段）
     */
    public List<AuthCorp> selectApiCorpOptions();
}
