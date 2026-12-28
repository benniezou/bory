
package com.bory.weaver.pojo.form.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.form.res.vo.DataReport;
import com.bory.weaver.pojo.form.res.vo.FormDataV3;

public class DataReportResultV3
extends MessageResult {
    private DataReport dataReport;
    private FormDataV3 formData;

    public DataReport getDataReport() {
        return this.dataReport;
    }

    public void setDataReport(DataReport dataReport) {
        this.dataReport = dataReport;
    }

    public FormDataV3 getFormData() {
        return this.formData;
    }

    public void setFormData(FormDataV3 formData) {
        this.formData = formData;
    }
}

