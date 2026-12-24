package com.bory.weaver.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.weaver.constant.WeaverConstants;
import com.bory.weaver.domain.WeaverApiToken;
import com.bory.weaver.mapper.WeaverApiTokenMapper;
import com.bory.weaver.service.IWeaverApiTokenService;
import com.bory.weaver.util.WeaverAuditSupport;
import com.bory.weaver.util.WeaverValidations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 泛微接口令牌登记服务实现。
 *
 * <p>写法约定（照物料域交付形状）：条件用 LambdaQueryWrapper 拼，更新一律自己写 CAS
 * （本模块没注册 OptimisticLockerInnerInterceptor，@Version 不会自动生效），
 * 活行唯一约束命中后把 DuplicateKeyException 翻成人话。</p>
 *
 * <p>本轮只做「登记 + 展示」：不发起任何 HTTP 调用、不刷新令牌、
 * 不写字段级留痕（本域字典与任务书表清单没有留痕表，见理解报告五.14）。
 * Q032/BORY-12-0074 起 refreshToken 改为 AES-256-GCM 密文落库（ENC: 前缀，
 * 双读单写过渡存量明文），查询出参一律掩码；appSecret / accessToken 仍按字典口径直通。</p>
 *
 * @author bory
 */
@Service
public class WeaverApiTokenServiceImpl implements IWeaverApiTokenService
{
    private static final String LABEL = "接口令牌登记";

    @Autowired
    private WeaverApiTokenMapper weaverApiTokenMapper;

    /** refreshToken 加密与掩码（Q032/BORY-12-0074） */
    @Autowired
    private CredentialCipher credentialCipher;

    /** 查询出参掩码：refreshToken 只进不出 */
    private WeaverApiToken masked(WeaverApiToken r)
    {
        if (r != null)
        {
            r.setRefreshToken(credentialCipher.mask(r.getRefreshToken()));
        }
        return r;
    }

    @Override
    public IPage<WeaverApiToken> selectPage(IPage<WeaverApiToken> page, WeaverApiToken query)
    {
        IPage<WeaverApiToken> result = weaverApiTokenMapper.selectPage(page, listWrapper(page, query));
        result.getRecords().forEach(this::masked);
        return result;
    }

    @Override
    public WeaverApiToken selectById(Long id)
    {
        WeaverValidations.notNull(id, "接口令牌登记记录");
        return masked(weaverApiTokenMapper.selectById(id));
    }

    @Override
    public WeaverApiToken selectByCode(String code)
    {
        if (StringUtils.isBlank(code))
        {
            return null;
        }
        return masked(weaverApiTokenMapper.selectOne(new LambdaQueryWrapper<WeaverApiToken>()
                .eq(WeaverApiToken::getCode, StringUtils.trim(code))
                .last("LIMIT 1")));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insert(WeaverApiToken r)
    {
        WeaverValidations.notNull(r, LABEL);
        validateForSave(r);
        deriveCode(r);
        r.setId(null);
        WeaverAuditSupport.onCreate(r);
        r.setIsDeleted(0);
        r.setVersion(0);
        if (StringUtils.isBlank(r.getStatus()))
        {
            r.setStatus(WeaverConstants.STATUS_VALID);
        }
        if (r.getRefreshCount() == null)
        {
            r.setRefreshCount(0);
        }
        // refreshToken 密文落库（Q032/BORY-12-0074）；encrypt 对已带 ENC: 前缀的值幂等
        r.setRefreshToken(credentialCipher.encrypt(StringUtils.trim(r.getRefreshToken())));
        try
        {
            weaverApiTokenMapper.insert(r);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(WeaverConstants.CODE_DUP_MSG);
        }
        return r.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int update(WeaverApiToken r)
    {
        WeaverValidations.notNull(r, LABEL);
        WeaverValidations.notNull(r.getId(), "接口令牌登记记录");
        WeaverValidations.notNull(r.getVersion(), "接口令牌登记记录的版本号");
        WeaverApiToken stored = weaverApiTokenMapper.selectById(r.getId());
        WeaverValidations.requireFound(stored, LABEL);
        validateForSave(r);
        deriveCode(r);
        // refreshToken 只进不出：详情页回显的是掩码，提交掩码 = 不修改，沿用库中密文；
        // 提交空视为清空（保持本方法「全量覆盖」语义）；提交新值则加密落库
        if (StringUtils.isBlank(r.getRefreshToken()))
        {
            r.setRefreshToken(null);
        }
        else if (credentialCipher.isMasked(StringUtils.trim(r.getRefreshToken())))
        {
            r.setRefreshToken(stored.getRefreshToken());
        }
        else
        {
            r.setRefreshToken(credentialCipher.encrypt(StringUtils.trim(r.getRefreshToken())));
        }
        WeaverAuditSupport.onUpdate(r);
        int rows = weaverApiTokenMapper.update(null, casUpdate(r));
        if (rows <= 0)
        {
            throw new ServiceException(WeaverConstants.CONFLICT_MSG);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteWeaverApiTokenByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请先选择要删除的接口令牌登记");
        }
        List<WeaverApiToken> stored = new ArrayList<>();
        for (Long id : ids)
        {
            WeaverApiToken row = weaverApiTokenMapper.selectById(id);
            WeaverValidations.requireFound(row, LABEL);
            stored.add(row);
        }
        int rows = 0;
        Date now = new Date();
        for (WeaverApiToken row : stored)
        {
            LambdaUpdateWrapper<WeaverApiToken> wrapper = new LambdaUpdateWrapper<WeaverApiToken>()
                    .eq(WeaverApiToken::getId, row.getId())
                    .eq(WeaverApiToken::getVersion, row.getVersion())
                    .eq(WeaverApiToken::getIsDeleted, 0)
                    .set(WeaverApiToken::getIsDeleted, 1)
                    .set(WeaverApiToken::getUpdateBy, WeaverAuditSupport.currentOperatorId())
                    .set(WeaverApiToken::getUpdateName, WeaverAuditSupport.currentOperatorName())
                    .set(WeaverApiToken::getGmtModified, now)
                    .set(WeaverApiToken::getVersion, row.getVersion() + 1);
            rows += weaverApiTokenMapper.update(null, wrapper);
        }
        if (rows < stored.size())
        {
            throw new ServiceException(WeaverConstants.CONFLICT_MSG);
        }
        return rows;
    }

    /** 保存前的必填与取值检查（活行唯一性交给库上的 uk + DuplicateKeyException） */
    private void validateForSave(WeaverApiToken r)
    {
        WeaverValidations.requireText(r.getName(), "企业名称");
        WeaverValidations.requireText(r.getCorpCode(), "企业唯一标识");
        WeaverValidations.requireText(r.getCorpUrl(), "企业OA地址");
        WeaverValidations.requireText(r.getAppKey(), "应用标识");
        WeaverValidations.requireText(r.getGrantType(), "授权类型");
        WeaverValidations.oneOf(StringUtils.trim(r.getStatus()), "令牌状态",
                WeaverConstants.STATUS_VALID, WeaverConstants.STATUS_DISABLED, WeaverConstants.STATUS_ERROR);
        WeaverValidations.notNegative(r.getRefreshCount(), "累计刷新次数");
    }

    /**
     * code 是 corp_code:app_key 拼合的服务端派生唯一列（来源见列注释）：
     * 新增与修改都按提交值重算，前端提交的 code 一律忽略，除此之外不加派生逻辑。
     */
    private void deriveCode(WeaverApiToken r)
    {
        r.setCode(StringUtils.trim(r.getCorpCode()) + WeaverConstants.CODE_SEPARATOR
                + StringUtils.trim(r.getAppKey()));
    }

    /** 全量覆盖：每一列都显式 set，未提交的列按 null 覆盖，不做部分更新 */
    private LambdaUpdateWrapper<WeaverApiToken> casUpdate(WeaverApiToken v)
    {
        return new LambdaUpdateWrapper<WeaverApiToken>()
                .eq(WeaverApiToken::getId, v.getId())
                .eq(WeaverApiToken::getVersion, v.getVersion())
                .eq(WeaverApiToken::getIsDeleted, 0)
                .set(WeaverApiToken::getCode, v.getCode())
                .set(WeaverApiToken::getName, StringUtils.trim(v.getName()))
                .set(WeaverApiToken::getCorpCode, StringUtils.trim(v.getCorpCode()))
                .set(WeaverApiToken::getCorpUrl, StringUtils.trim(v.getCorpUrl()))
                .set(WeaverApiToken::getAppKey, StringUtils.trim(v.getAppKey()))
                .set(WeaverApiToken::getAppSecret, v.getAppSecret())
                .set(WeaverApiToken::getAccessToken, v.getAccessToken())
                .set(WeaverApiToken::getRefreshToken, v.getRefreshToken())
                .set(WeaverApiToken::getGrantType, StringUtils.trim(v.getGrantType()))
                .set(WeaverApiToken::getExpiresTime, v.getExpiresTime())
                .set(WeaverApiToken::getRefreshThreshold, v.getRefreshThreshold())
                .set(WeaverApiToken::getLastRefreshAt, v.getLastRefreshAt())
                .set(WeaverApiToken::getRefreshCount, v.getRefreshCount())
                .set(WeaverApiToken::getErrorMsg, v.getErrorMsg())
                .set(WeaverApiToken::getStatus, StringUtils.trim(v.getStatus()))
                .set(WeaverApiToken::getCompanyId, v.getCompanyId())
                .set(WeaverApiToken::getFactoryId, v.getFactoryId())
                .set(WeaverApiToken::getPlantCode, v.getPlantCode())
                .set(WeaverApiToken::getRemark, v.getRemark())
                .set(WeaverApiToken::getUpdateBy, v.getUpdateBy())
                .set(WeaverApiToken::getUpdateName, v.getUpdateName())
                .set(WeaverApiToken::getGmtModified, v.getGmtModified())
                .set(WeaverApiToken::getVersion, v.getVersion() + 1);
    }

    /** 非空即等值，企业与应用标识走模糊；调用方没带排序时给稳定默认序 */
    private LambdaQueryWrapper<WeaverApiToken> listWrapper(IPage<WeaverApiToken> page, WeaverApiToken query)
    {
        LambdaQueryWrapper<WeaverApiToken> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            wrapper.like(StringUtils.isNotEmpty(query.getCode()), WeaverApiToken::getCode,
                    StringUtils.trim(query.getCode()));
            wrapper.like(StringUtils.isNotEmpty(query.getName()), WeaverApiToken::getName,
                    StringUtils.trim(query.getName()));
            wrapper.like(StringUtils.isNotEmpty(query.getCorpCode()), WeaverApiToken::getCorpCode,
                    StringUtils.trim(query.getCorpCode()));
            wrapper.like(StringUtils.isNotEmpty(query.getAppKey()), WeaverApiToken::getAppKey,
                    StringUtils.trim(query.getAppKey()));
            wrapper.eq(StringUtils.isNotEmpty(query.getGrantType()), WeaverApiToken::getGrantType,
                    StringUtils.trim(query.getGrantType()));
            wrapper.eq(StringUtils.isNotEmpty(query.getStatus()), WeaverApiToken::getStatus,
                    StringUtils.trim(query.getStatus()));
            wrapper.eq(query.getCompanyId() != null, WeaverApiToken::getCompanyId, query.getCompanyId());
            wrapper.eq(query.getFactoryId() != null, WeaverApiToken::getFactoryId, query.getFactoryId());
            wrapper.eq(StringUtils.isNotEmpty(query.getPlantCode()), WeaverApiToken::getPlantCode,
                    StringUtils.trim(query.getPlantCode()));
        }
        if (page == null || page.orders() == null || page.orders().isEmpty())
        {
            wrapper.orderByDesc(WeaverApiToken::getGmtModified).orderByDesc(WeaverApiToken::getId);
        }
        return wrapper;
    }
}
