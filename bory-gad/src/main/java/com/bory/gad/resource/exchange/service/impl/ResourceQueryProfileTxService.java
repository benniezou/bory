package com.bory.gad.resource.exchange.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceQueryProfile;
import com.bory.gad.resource.exchange.mapper.ResourceQueryProfileMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 资源个人查询方案写事务：新增/编辑默认方案切换、物理删除与唯一键冲突翻译，并记录幂等键。
 */
@Service
public class ResourceQueryProfileTxService {

    static final String BIZ = ExchangeConstants.BIZ_QUERY_PROFILE;

    private static final String PROFILE_LABEL = "GAD办公资源查询方案";

    private final ResourceQueryProfileMapper profileMapper;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceQueryProfileTxService(ResourceQueryProfileMapper profileMapper,
                                         IdempotencyGuard idempotencyGuard) {
        this.profileMapper = profileMapper;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceQueryProfile profile, int isDefault, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        profile.setIsDefault(isDefault);
        profile.setCreatedAt(now);
        profile.setUpdatedAt(now);
        if (isDefault == 1) {
            profileMapper.update(null, Wrappers.<ResourceQueryProfile>lambdaUpdate()
                    .set(ResourceQueryProfile::getIsDefault, 0)
                    .set(ResourceQueryProfile::getUpdatedAt, now)
                    .eq(ResourceQueryProfile::getCompanyId, profile.getCompanyId())
                    .eq(ResourceQueryProfile::getEmployeeId, profile.getEmployeeId())
                    .eq(ResourceQueryProfile::getIsDefault, 1));
        }
        try {
            profileMapper.insert(profile);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("方案编码已存在");
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, profile.getId(),
                profile.getCompanyId(), operator.getOperatorId());
        return profile.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceQueryProfile current, ResourceQueryProfile patch, int isDefault,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        if (isDefault == 1) {
            profileMapper.update(null, Wrappers.<ResourceQueryProfile>lambdaUpdate()
                    .set(ResourceQueryProfile::getIsDefault, 0)
                    .set(ResourceQueryProfile::getUpdatedAt, now)
                    .eq(ResourceQueryProfile::getCompanyId, current.getCompanyId())
                    .eq(ResourceQueryProfile::getEmployeeId, patch.getEmployeeId())
                    .eq(ResourceQueryProfile::getIsDefault, 1)
                    .ne(ResourceQueryProfile::getId, current.getId()));
        }
        int rows;
        try {
            rows = profileMapper.update(null, Wrappers.<ResourceQueryProfile>lambdaUpdate()
                    .set(ResourceQueryProfile::getEmployeeId, patch.getEmployeeId())
                    .set(ResourceQueryProfile::getProfileCode, patch.getProfileCode())
                    .set(ResourceQueryProfile::getProfileName, patch.getProfileName())
                    .set(ResourceQueryProfile::getQueryConfig, patch.getQueryConfig())
                    .set(ResourceQueryProfile::getColumnConfig, patch.getColumnConfig())
                    .set(ResourceQueryProfile::getSortConfig, patch.getSortConfig())
                    .set(ResourceQueryProfile::getIsDefault, isDefault)
                    .set(ResourceQueryProfile::getUpdatedAt, now)
                    .eq(ResourceQueryProfile::getId, current.getId())
                    .eq(ResourceQueryProfile::getCompanyId, current.getCompanyId()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("方案编码已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, PROFILE_LABEL);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(ResourceQueryProfile current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = profileMapper.delete(Wrappers.<ResourceQueryProfile>lambdaQuery()
                .eq(ResourceQueryProfile::getId, current.getId())
                .eq(ResourceQueryProfile::getCompanyId, current.getCompanyId()));
        OptimisticLockUtils.checkUpdated(rows, PROFILE_LABEL);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void setDefault(ResourceQueryProfile current, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        profileMapper.update(null, Wrappers.<ResourceQueryProfile>lambdaUpdate()
                .set(ResourceQueryProfile::getIsDefault, 0)
                .set(ResourceQueryProfile::getUpdatedAt, now)
                .eq(ResourceQueryProfile::getCompanyId, current.getCompanyId())
                .eq(ResourceQueryProfile::getEmployeeId, current.getEmployeeId())
                .eq(ResourceQueryProfile::getIsDefault, 1)
                .ne(ResourceQueryProfile::getId, current.getId()));
        int rows = profileMapper.update(null, Wrappers.<ResourceQueryProfile>lambdaUpdate()
                .set(ResourceQueryProfile::getIsDefault, 1)
                .set(ResourceQueryProfile::getUpdatedAt, now)
                .eq(ResourceQueryProfile::getId, current.getId())
                .eq(ResourceQueryProfile::getCompanyId, current.getCompanyId()));
        OptimisticLockUtils.checkUpdated(rows, PROFILE_LABEL);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
