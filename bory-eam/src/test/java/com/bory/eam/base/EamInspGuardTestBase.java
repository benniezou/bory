package com.bory.eam.base;

import com.bory.gad.common.support.OperatorContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.MockedStatic;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * EAM 守卫类单测基类（EAM-00-B B4 随 insp 引擎自 bory-gad 迁入）：用静态 mock 固定
 * {@link OperatorContext#current()} 返回的操作人，口径与 GAD {@code BaseGuardTestBase} 一致。
 */
public abstract class EamInspGuardTestBase {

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
