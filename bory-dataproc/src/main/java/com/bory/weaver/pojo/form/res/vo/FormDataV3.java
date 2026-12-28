
package com.bory.weaver.pojo.form.res.vo;

import java.io.Serializable;
import java.util.List;

public class FormDataV3
implements Serializable {
    private String id;
    private String name;
    private List<DataDetailV3> dataDetails;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<DataDetailV3> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<DataDetailV3> dataDetails) {
        this.dataDetails = dataDetails;
    }
}

