package com.bory.qms.service;

import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.domain.QmCapa;
import com.bory.qms.domain.dto.QmsDtos.CapaActionCompleteDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaActionDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaVerifyDTO;

/**
 * CAPA 服务（OPEN→ANALYZING→ACTION→VERIFYING→CLOSED；验证失败退回 ACTION）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface ICapaService
{
    IPage<QmCapa> selectPage(Page<QmCapa> page, QmCapa query);

    Map<String, Object> detail(Long id);

    QmCapa get(Long id);

    Long create(CapaCreateDTO dto, Long userId);

    void update(CapaCreateDTO dto, Long id, Long userId);

    void analyze(Long capaId, String rootCauseMethod, String rootCauseDescription, Long userId);

    Long addAction(CapaActionDTO dto, Long userId);

    void completeAction(CapaActionCompleteDTO dto, Long userId);

    void verify(CapaVerifyDTO dto, Long userId);

    void cancel(Long id, String reason, Long userId);
}
