package com.bory.gad.purchase;

import com.bory.gad.common.support.OperatorContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.MockedStatic;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 守卫类单测基类：用静态 mock 固定 {@link OperatorContext#current()} 返回的操作人，
 * 才能验证「申请人/审核人/处置人/盘点人不得自审自过账」等角色分离规则。
 */
public abstract class PurchaseGuardTestBase {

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
