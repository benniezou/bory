package com.bory.scm.supplier.governance.service;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.governance.domain.ScmDataRetentionPolicy;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRule;
import com.bory.scm.supplier.governance.domain.ScmReconciliationDetail;
import com.bory.scm.supplier.governance.domain.ScmReconciliationTask;
import com.bory.scm.supplier.governance.domain.ScmStateTransitionLog;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeAssignmentCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeRuleCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeRuleQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationDetailQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationExecutionRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationResolutionRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationTaskCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationTaskQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.RetentionPolicyCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.RetentionPolicyQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.StateTransitionLogQuery;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.StateTransitionRequest;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.DataScopeAssignmentVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.DataScopeRuleVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationDetailVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationExecutionVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationTaskVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.RetentionPolicyVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.StateTransitionLogVO;

public interface IScmDataGovernanceService
{
    DataScopeRuleVO createDataScopeRule(DataScopeRuleCreateRequest request, Long operatorId);

    IPage<DataScopeRuleVO> pageDataScopeRules(Page<ScmDataScopeRule> page,
            DataScopeRuleQuery query);

    DataScopeRuleVO dataScopeRuleDetail(Long ruleId);

    DataScopeAssignmentVO assignDataScope(DataScopeAssignmentCreateRequest request,
            Long operatorId, LocalDateTime assignedAt);

    DataScopeAssignmentVO revokeDataScopeAssignment(Long assignmentId, Long operatorId,
            LocalDateTime revokedAt);

    ReconciliationTaskVO createReconciliationTask(ReconciliationTaskCreateRequest request,
            Long operatorId);

    ReconciliationTaskVO reconciliationTaskDetail(Long taskId);

    IPage<ReconciliationTaskVO> pageReconciliationTasks(Page<ScmReconciliationTask> page,
            ReconciliationTaskQuery query);

    ReconciliationExecutionVO submitReconciliationExecution(Long taskId,
            ReconciliationExecutionRequest request, LocalDateTime executedAt);

    IPage<ReconciliationDetailVO> pageReconciliationDetails(
            Page<ScmReconciliationDetail> page, ReconciliationDetailQuery query);

    ReconciliationDetailVO resolveReconciliationDetail(Long detailId,
            ReconciliationResolutionRequest request, Long operatorId, LocalDateTime resolvedAt);

    StateTransitionLogVO appendStateTransition(StateTransitionRequest request);

    IPage<StateTransitionLogVO> pageStateTransitionLogs(Page<ScmStateTransitionLog> page,
            StateTransitionLogQuery query);

    StateTransitionLogVO stateTransitionLogDetail(Long logId);

    RetentionPolicyVO createRetentionPolicy(RetentionPolicyCreateRequest request,
            Long operatorId);

    IPage<RetentionPolicyVO> pageRetentionPolicies(Page<ScmDataRetentionPolicy> page,
            RetentionPolicyQuery query);

    RetentionPolicyVO retentionPolicyDetail(Long policyId);
}
