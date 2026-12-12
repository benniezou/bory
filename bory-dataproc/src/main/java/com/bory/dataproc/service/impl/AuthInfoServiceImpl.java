package com.bory.dataproc.service.impl;

import java.util.*;
import java.util.stream.Collectors;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthDefinitionMapper;
import com.bory.dataproc.service.IAuthDefinitionService;
import com.bory.system.helper.UserInfoHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.service.IAuthInfoService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 应用信息Service业务层处理
 * <p>
 * 实现应用信息的 CRUD 操作，包括：
 * - 查询时自动填充关联的公司信息和创建人/更新人信息
 * - 删除时级联删除下属的接口定义和参数（通过 SpringUtils.getBean 解决循环依赖）
 * - 提供选择器查询接口供前端下拉使用
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@Service
public class AuthInfoServiceImpl implements IAuthInfoService
{
    /** 应用信息Mapper */
    @Autowired
    private AuthInfoMapper apiAppMapper;

    /** 公司信息Mapper，用于查询关联的公司信息 */
    @Autowired
    private AuthCorpMapper apiCorpMapper;

    /** 接口定义Mapper，用于删除前查询关联的接口定义 */
    @Autowired
    private AuthDefinitionMapper definitionMapper;

    /** 用户信息解析助手，用于填充创建人/更新人信息 */
    @Autowired
    private UserInfoHelper userInfoHelper;

    /** appSecret AES-256-GCM 加解密与掩码（Q032/BORY-12-0074） */
    @Autowired
    private CredentialCipher credentialCipher;

    /** 查询出参统一掩码：凭据只进不出，界面/导出都不回明文 */
    private void maskSecret(AuthInfo app)
    {
        if (app != null)
        {
            app.setAppSecret(credentialCipher.mask(app.getAppSecret()));
        }
    }

    /**
     * 根据ID查询应用信息，同时填充关联的公司信息
     *
     * @param id 应用主键ID
     * @return 应用信息（含公司信息），若不存在则返回 null
     */
    @Override
    public AuthInfo selectApiAppById(Long id)
    {
        AuthInfo app = apiAppMapper.selectById(id);
        if (app != null && app.getCorpId() != null)
        {
            app.setCorp(apiCorpMapper.selectById(app.getCorpId()));
        }
        maskSecret(app);
        return app;
    }
    /**
     * 根据ID查询应用信息，同时填充关联的公司信息
     *
     * @param ids 应用主键ID
     * @return 应用信息（含公司信息），若不存在则返回 null
     */
    @Override
    public List<AuthInfo> selectApiAppByIds(List<Long> ids)
    {
        List<AuthInfo> apps = apiAppMapper.selectByIds(ids);
        apps.forEach(this::maskSecret);
        return apps;
    }

    /**
     * 查询应用信息列表
     * <p>
     * 支持按应用名称模糊查询、按公司ID精确查询。
     * 查询结果会自动填充关联的公司信息和创建人/更新人信息。
     * </p>
     *
     * @param apps 查询条件
     * @return 应用信息集合
     */
    @Override
    public List<AuthInfo> selectApiAppList(AuthInfo apps)
    {
        List<AuthInfo> list = apiAppMapper.selectList(appWrapper(apps));
        // 填充关联的公司信息
        fillCorpInfo(list);
        // 填充创建人/更新人信息
        userInfoHelper.resolve(list);
        list.forEach(this::maskSecret);
        return list;
    }

    /**
     * 分页查询应用信息
     * <p>
     * 条件构造与 {@link #selectApiAppList(AuthInfo)} 共用 {@link #appWrapper(AuthInfo)}，
     * 避免两个入口的筛选口径不一致。关联信息与人员信息只对当前页的记录填充：
     * fillCorpInfo 本身是按 corpId 去重后的批量查，页内行数有限，
     * 不存在“分页了 SQL 但没分页 N+1 填充”的问题。
     * </p>
     *
     * @param page 分页参数
     * @param apps 查询条件
     * @return 分页结果
     */
    @Override
    public IPage<AuthInfo> selectApiAppPage(Page<AuthInfo> page, AuthInfo apps)
    {
        IPage<AuthInfo> result = apiAppMapper.selectPage(page, appWrapper(apps));
        List<AuthInfo> list = result.getRecords();
        // 填充关联的公司信息
        fillCorpInfo(list);
        // 填充创建人/更新人信息
        userInfoHelper.resolve(list);
        // 列表与导出共用本方法：掩码后导出文件里也不会有明文
        list.forEach(this::maskSecret);
        return result;
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private LambdaQueryWrapper<AuthInfo> appWrapper(AuthInfo apps)
    {
        return new LambdaQueryWrapper<AuthInfo>()
                .like(apps.getAppName() != null, AuthInfo::getAppName, apps.getAppName())
                .eq(apps.getCorpId() != null, AuthInfo::getCorpId, apps.getCorpId());
    }

    /**
     * 新增应用信息，自动设置创建时间
     *
     * @param apps 应用信息
     * @return 受影响的行数
     */
    @Override
    public int insertApiApp(AuthInfo apps)
    {
        apps.setCreateBy(SecurityUtils.getUsername());
        apps.setGmtCreate(DateUtils.getNowDate());
        apps.setUpdateBy(SecurityUtils.getUsername());
        apps.setGmtModified(DateUtils.getNowDate());
        // Secret 密文落库（ENC: 前缀），存量明文行由 decryptCompat 过渡
        apps.setAppSecret(credentialCipher.encrypt(apps.getAppSecret()));
        return apiAppMapper.insert(apps);
    }

    /**
     * 修改应用信息，自动设置更新时间
     *
     * @param apps 应用信息
     * @return 受影响的行数
     */
    @Override
    public int updateApiApp(AuthInfo apps)
    {
        apps.setUpdateBy(SecurityUtils.getUsername());
        apps.setGmtModified(DateUtils.getNowDate());
        // Secret 只进不出：未提交或提交的是掩码值视为「不修改」，置 null 让 NOT_NULL 策略跳过该列；
        // 提交新值才加密落库（encrypt 对已带 ENC: 前缀的值幂等）
        if (StringUtils.isEmpty(apps.getAppSecret()) || credentialCipher.isMasked(apps.getAppSecret()))
        {
            apps.setAppSecret(null);
        }
        else
        {
            apps.setAppSecret(credentialCipher.encrypt(apps.getAppSecret()));
        }
        return apiAppMapper.updateById(apps);
    }

    /**
     * 批量删除应用信息（级联删除关联的接口定义和参数）
     * <p>
     * 删除流程：
     * 1. 查询所有属于待删除应用的接口定义
     * 2. 通过 SpringUtils.getBean 获取接口定义Service（避免循环依赖）
     * 3. 调用接口定义Service的删除方法（会自动级联删除参数）
     * 4. 最后删除应用本身
     * </p>
     *
     * @param ids 需要删除的应用主键ID数组
     * @return 受影响的行数
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int deleteApiAppByIds(Long[] ids)
    {
        // 查询待删除应用下的所有接口定义
        List<AuthDefinition> definitions = definitionMapper.selectList(
                new LambdaQueryWrapper<AuthDefinition>()
                        .in(AuthDefinition ::getAppId, List.of(ids)));
        // 如果存在关联的接口定义，级联删除
        if (!definitions.isEmpty())
        {
            Long[] defIds = definitions.stream()
                    .map(AuthDefinition ::getId)
                    .toArray(Long[]::new);
            // 使用 SpringUtils.getBean 获取代理对象，避免循环依赖
            IAuthDefinitionService definitionService = SpringUtils.getBean(IAuthDefinitionService.class);
            definitionService.deleteDefinitionByIds(defIds);
        }
        // 删除应用本身
        return apiAppMapper.deleteByIds(List.of(ids));
    }

    /**
     * 删除单个应用信息，委托给批量删除方法
     *
     * @param id 应用主键ID
     * @return 受影响的行数
     */
    @Override
    public int deleteApiAppById(Long id)
    {
        return deleteApiAppByIds(new Long[] { id });
    }

    /**
     * 查询应用信息选择器列表（精简字段，仅返回 id、appName、appKey）
     *
     * @param apps 查询条件（支持按公司ID筛选）
     * @return 精简的应用信息集合
     */
    @Override
    public List<AuthInfo> selectApiAppOptions(AuthInfo apps)
    {
        return apiAppMapper.selectList(new LambdaQueryWrapper<AuthInfo>()
                .select(AuthInfo::getId, AuthInfo::getAppName, AuthInfo::getAppKey)
                .eq(apps.getCorpId() != null, AuthInfo::getCorpId, apps.getCorpId()));
    }

    /**
     * 批量填充应用列表中的关联公司信息
     * <p>
     * 优化策略：先收集所有不重复的 corpId，一次性批量查询，再通过 Map 映射回各应用。
     * 避免 N+1 查询问题。
     * </p>
     *
     * @param list 应用信息列表
     */
    private void fillCorpInfo(List<AuthInfo> list)
    {
        if (list == null || list.isEmpty())
        {
            return;
        }
        // 收集所有不重复的公司ID
        Set<Long> corpIds = list.stream()
                .map(AuthInfo::getCorpId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (corpIds.isEmpty())
        {
            return;
        }
        // 批量查询公司信息并构建 Map
        Map<Long, AuthCorp> corpMap = apiCorpMapper.selectBatchIds(new ArrayList<>(corpIds))
                .stream()
                .collect(Collectors.toMap(AuthCorp::getId, c -> c));
        // 将公司信息映射到对应的应用
        for (AuthInfo app : list)
        {
            if (app.getCorpId() != null)
            {
                app.setCorp(corpMap.get(app.getCorpId()));
            }
        }
    }
}
