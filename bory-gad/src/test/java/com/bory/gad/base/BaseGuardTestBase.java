package com.bory.gad.base;

import com.bory.gad.common.support.OperatorContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.MockedStatic;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * GAD-01 基础域守卫类单测基类：用静态 mock 固定 {@link OperatorContext#current()} 返回的操作人，
 * 用于验证审核/终止不得由制单人/提交人本人执行等角色分离规则。
 */
public abstract class BaseGuardTestBase {

    protected MockedStatic<OperatorContext> operatorStatic;

    protected OperatorContext operator;

    @BeforeEach
    void openOperatorContext() {
        operator = mock(OperatorContext.class);
        operatorStatic = mockStatic(OperatorContext.class);
        operatorStatic.when(OperatorContext::current).thenReturn(operator);
        setOperator(2L);
    }

    @AfterEach
    void closeOperatorContext() {
        if (operatorStatic != null) {
            operatorStatic.close();
        }
    }

    protected void setOperator(long operatorId) {
        when(operator.getOperatorId()).thenReturn(operatorId);
        when(operator.getOperatorName()).thenReturn("user-" + operatorId);
    }
}
