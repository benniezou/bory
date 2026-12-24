
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;
import java.util.List;

public class DocSubNodeResult
implements Serializable {
    private List<DocNode> nodes;

    public List<DocNode> getNodes() {
        return this.nodes;
    }

    public void setNodes(List<DocNode> nodes) {
        this.nodes = nodes;
    }
}

