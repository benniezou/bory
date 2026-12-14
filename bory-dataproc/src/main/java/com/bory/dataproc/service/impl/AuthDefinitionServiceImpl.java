package com.bory.dataproc.service.impl;

import java.util.*;
import java.util.stream.Collectors;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthParamMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.exception.ServiceException;
import org.springframework.transaction.annotation.Transactional;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.domain.AuthParam;
import com.bory.dataproc.mapper.AuthDefinitionMapper;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.service.IAuthDefinitionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 接口定义Service业务层处理
 * <p>
 * 实现接口定义的 CRUD 操作，核心逻辑包括：
 * - 查询时自动填充关联的参数列表和应用信息
 * - 新增前先物理删除同名记录（避免唯一键冲突）
 * - 更新时采用"先删旧参数再插新参数"策略管理关联参数
 * - 删除时级联删除关联的参数
 * - 所有写操作均在事务内执行
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@Service
public class AuthDefinitionServiceImpl implements IAuthDefinitionService
{
    /** 单个接口定义的参数数量上限 */
    private static final int MAX_PARAMS_PER_DEFINITION = 1000;

    /** 批量插入参数的单批行数上限 */
    private static final int INSERT_BATCH_CHUNK_SIZE = 200;

    /** 接口定义Mapper */
    @Autowired
    private AuthDefinitionMapper definitionMapper;

    /** 接口参数Mapper，用于管理关联的参数数据 */
    @Autowired
    private AuthParamMapper apiParamMapper;

    /** 应用信息Mapper，用于查询关联的应用信息 */
    @Autowired
    private AuthInfoMapper apiAppMapper;
    /** 应用信息Mapper，用于查询关联的应用信息 */
    @Autowired
    private AuthCorpMapper apiCorpMapper;
    /**
     * 根据ID查询接口定义（含关联的参数列表和应用信息）
     * <p>
     * 参数列表按 sortOrder 升序排列。
     * </p>
     *
     * @param id 接口定义主键ID
     * @return 接口定义信息，若不存在则返回 null
     */
    @Override
    public AuthDefinition selectDefinitionById(Long id)
    {
        AuthDefinition definition = definitionMapper.selectById(id);
        if (definition != null)
        {
            // 查询关联的参数列表，按排序号升序
            definition.setApiParamList(apiParamMapper.selectList(
                    new LambdaQueryWrapper<AuthParam>()
                            .eq(AuthParam::getApiId, id)
                            .orderByAsc(AuthParam::getSortOrder)));
            // 填充关联的应用信息
            if (definition.getAppId() != null)
            {
                definition.setApp(apiAppMapper.selectById(definition.getAppId()));
            }
        }
        return definition;
    }



    /**
     * 根据ID查询接口定义（含关联的参数列表和应用信息）
     * <p>
     * 参数列表按 sortOrder 升序排列。
     * </p>
     */
    @Override
    public List<AuthDefinition> selectDefinitionByIds(List<Long> ids)
    {
        List<AuthDefinition> definitions = definitionMapper.selectByIds(ids);
        if (definitions != null && !definitions.isEmpty()){
            for (AuthDefinition definition : definitions){
                definition.setApiParamList(apiParamMapper.selectList(
                        new LambdaQueryWrapper<AuthParam>()
                                .eq(AuthParam::getApiId, definition.getId())
                                .orderByAsc(AuthParam::getSortOrder)));
            }
        }

        return definitions;
    }

        /**
         * 查询接口定义列表（含关联的参数列表和应用信息）
         * <p>
         * 支持按接口名称和接口路径模糊查询。
         * 查询结果会自动填充参数列表和应用信息。
         * </p>
         *
         * @param definition 查询条件
         * @return 接口定义集合
         */
    @Override
    public List<AuthDefinition> selectDefinitionList(AuthDefinition definition)
    {
        List<AuthDefinition> list = definitionMapper.selectList(definitionWrapper(definition));
        // 批量填充关联的参数列表
        fillApiParamList(list);
        // 批量填充关联的应用信息
        fillAppInfo(list);
        return list;
    }

    /**
     * 分页查询接口定义
     * <p>
     * 条件与 {@link #selectDefinitionList(AuthDefinition)} 共用 definitionWrapper，
     * 参数列表与应用信息都是按 ID 去重后的批量查（fillApiParamList / fillAppInfo），
     * 只针对本页记录执行，行数有上限。
     * </p>
     *
     * @param page       分页参数
     * @param definition 查询条件
     * @return 分页结果
     */
    @Override
    public IPage<AuthDefinition> selectDefinitionPage(Page<AuthDefinition> page, AuthDefinition definition)
    {
        IPage<AuthDefinition> result = definitionMapper.selectPage(page, definitionWrapper(definition));
        List<AuthDefinition> list = result.getRecords();
        // 批量填充关联的参数列表
        fillApiParamList(list);
        // 批量填充关联的应用信息
        fillAppInfo(list);
        return result;
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private LambdaQueryWrapper<AuthDefinition> definitionWrapper(AuthDefinition definition)
    {
        LambdaQueryWrapper<AuthDefinition> wrapper = new LambdaQueryWrapper<>(definition);
        if (StringUtils.isNotEmpty(definition.getApiName()))
        {
            wrapper.like(AuthDefinition::getApiName, definition.getApiName());
        }
        if (StringUtils.isNotEmpty(definition.getApiUrl()))
        {
            wrapper.like(AuthDefinition::getApiUrl, definition.getApiUrl());
        }
        return wrapper;
    }

    /**
     * 新增接口定义（同步保存关联的参数列表）
     * <p>
     * 操作流程：
     * 1. 设置创建时间
     * 2. 物理删除同名记录（清除已逻辑删除的旧数据，避免唯一键冲突）
     * 3. 插入新的接口定义
     * 4. 批量插入关联的参数
     * </p>
     *
     * @param definition 接口定义信息
     * @return 受影响的行数
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
        public int insertDefinition(AuthDefinition definition)
    {
        // 同名在用定义不允许静默覆盖（active 行存在时直接报错，避免误删在用配置）
        Long activeCount = definitionMapper.selectCount(new LambdaQueryWrapper<AuthDefinition>()
                .eq(AuthDefinition::getAppId, definition.getAppId())
                .eq(AuthDefinition::getApiName, definition.getApiName()));
        if (activeCount != null && activeCount > 0)
        {
            throw new ServiceException("接口定义已存在：" + definition.getAppId() + "/" + definition.getApiName());
        }
        // 物理删除已逻辑删除的同名记录，避免唯一键约束冲突
        definitionMapper.physicalDeleteByAppIdAndApiName(definition.getAppId(), definition.getApiName());
        definition.setCreateBy(SecurityUtils.getUserId());
        definition.setGmtCreate(DateUtils.getNowDate());
        definition.setUpdateBy(SecurityUtils.getUserId());
        definition.setGmtModified(DateUtils.getNowDate());
        int rows = definitionMapper.insert(definition);
        // 保存关联的参数
        insertApiParam(definition);
        return rows;
    }

    /**
     * 更新接口定义（先删旧参数再插新参数）
     * <p>
     * 操作流程：
     * 1. 设置更新时间
     * 2. 更新接口定义基本信息
     * 3. 删除旧的关联参数
     * 4. 重新插入新的参数列表
     * </p>
     *
     * @param definition 接口定义信息
     * @return 受影响的行数
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int updateDefinition(AuthDefinition definition)
    {
        definition.setUpdateBy(SecurityUtils.getUserId());
        definition.setGmtModified(DateUtils.getNowDate());
        int rows = definitionMapper.updateById(definition);
        // 根据接口定义ID物理删除所有旧参数
        apiParamMapper.deleteByDefinitionId(definition.getId());
        // 重新插入新的参数
        insertApiParam(definition);
        return rows;
    }

    /**
     * 批量删除接口定义（级联删除关联的参数）
     *
     * @param ids 需要删除的接口定义主键ID数组
     * @return 受影响的行数
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteDefinitionByIds(Long[] ids)
    {
        List<Long> idList = List.of(ids);
        // 删除前清理同 (app_id, api_name) 的历史逻辑删除行，避免 uk_definition_app_id_api_name 二次软删 1062
        List<AuthDefinition> definitions = definitionMapper.selectBatchIds(idList);
        for (AuthDefinition definition : definitions)
        {
            definitionMapper.physicalDeleteByAppIdAndApiName(definition.getAppId(), definition.getApiName());
        }
        // 先级联删除关联的参数
        apiParamMapper.delete(new LambdaQueryWrapper<AuthParam>()
                .in(AuthParam::getApiId, idList));
        // 再删除接口定义本身
        return definitionMapper.deleteByIds(idList);
    }

    /**
     * 删除单个接口定义（级联删除关联的参数）
     *
     * @param id 接口定义主键ID
     * @return 受影响的行数
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteDefinitionById(Long id)
    {
        return deleteDefinitionByIds(new Long[] { id });
    }

    /**
     * 查询接口定义选择器列表（精简字段，仅返回 id、apiName、definition）
     *
     * @param definition 查询条件（支持按应用ID筛选）
     * @return 精简的接口定义集合
     */
    @Override
    public List<AuthDefinition> selectDefinitionOptions(AuthDefinition definition)
    {
        return definitionMapper.selectList(new LambdaQueryWrapper<AuthDefinition>()
                .select(AuthDefinition::getId, AuthDefinition::getApiName, AuthDefinition::getApiUrl)
                .eq(definition.getAppId() != null, AuthDefinition::getAppId, definition.getAppId()));
    }

    /**
     * 批量填充接口定义列表中的关联参数
     * <p>
     * 优化策略：先收集所有接口定义ID，通过自定义 SQL 一次性批量查询参数，
     * 再按 apiId 分组映射回各接口定义，避免 N+1 查询问题。
     * </p>
     *
     * @param list 接口定义列表
     */
    private void fillApiParamList(List<AuthDefinition> list)
    {
        if (list == null || list.isEmpty())
        {
            return;
        }
        // 收集所有接口定义ID
        List<Long> apiIds = list.stream()
                .map(AuthDefinition::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (apiIds.isEmpty())
        {
            return;
        }
        // 批量查询参数并按 apiId 分组
        Map<Long, List<AuthParam>> paramsByApiId = apiParamMapper.selectParamsByApiIds(apiIds)
                .stream()
                .collect(Collectors.groupingBy(AuthParam::getApiId));
        // 将参数列表映射到对应的接口定义
        for (AuthDefinition config : list)
        {
            config.setApiParamList(paramsByApiId.getOrDefault(config.getId(), Collections.emptyList()));
        }
    }

    /**
     * 批量填充接口定义列表中的关联应用信息
     * <p>
     * 优化策略：先收集所有不重复的 appId，一次性批量查询，再通过 Map 映射回各接口定义。
     * </p>
     *
     * @param list 接口定义列表
     */
    private void fillAppInfo(List<AuthDefinition> list)
    {
        if (list == null || list.isEmpty())
        {
            return;
        }
        // 收集所有不重复的应用ID
        Set<Long> appIds = list.stream()
                .map(AuthDefinition::getAppId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (appIds.isEmpty())
        {
            return;
        }
        // 批量查询应用信息并构建 Map
        Map<Long, AuthInfo> appMap = apiAppMapper.selectBatchIds(new ArrayList<>(appIds))
                .stream()
                .collect(Collectors.toMap(AuthInfo::getId, a -> a));
        // 将应用信息映射到对应的接口定义
        for (AuthDefinition def : list)
        {
            if (def.getAppId() != null)
            {
                def.setApp(appMap.get(def.getAppId()));
            }
        }
    }

    /**
     * 保存接口定义关联的参数列表
     * <p>
     * 遍历参数列表，清空原有ID（确保生成新ID），设置关联的接口定义ID，然后批量插入。
     * </p>
     *
     * @param definition 接口定义（含参数列表）
     */
    private void insertApiParam(AuthDefinition definition)
    {
        List<AuthParam> apiParamList = definition.getApiParamList();
        if (StringUtils.isNotNull(apiParamList))
        {
            // 单定义参数上限拦截：删除旧参数前拒绝，避免超长请求撑大 INSERT 包与锁范围
            if (apiParamList.size() > MAX_PARAMS_PER_DEFINITION)
            {
                throw new ServiceException("接口参数数量超出上限：" + MAX_PARAMS_PER_DEFINITION);
            }
            for (AuthParam apiParam : apiParamList)
            {
                apiParam.setId(null);
                apiParam.setApiId(definition.getId());
            }
            apiParamMapper.deleteByDefinitionId(definition.getId());
            // 按固定行数分批插入，控制单条 INSERT 的 SQL 包大小
            for (int from = 0; from < apiParamList.size(); from += INSERT_BATCH_CHUNK_SIZE)
            {
                int to = Math.min(from + INSERT_BATCH_CHUNK_SIZE, apiParamList.size());
                apiParamMapper.insertBatch(apiParamList.subList(from, to));
            }
        }
    }
}
