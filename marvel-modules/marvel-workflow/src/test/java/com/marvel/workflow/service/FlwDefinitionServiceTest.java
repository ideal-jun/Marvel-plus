package com.marvel.workflow.service;

import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlwDefinitionServiceTest {

    @Test
    void eventNodesDoNotRequireAssignee() {
        for (String eventType : new String[]{"MESSAGE_START", "TIMER_CATCH", "ERROR_BOUNDARY", "TERMINATE_END"}) {
            FlowNode node = new FlowNode()
                .setNodeType(NodeType.BETWEEN.getKey())
                .setNodeCode("event")
                .setEventType(eventType);
            assertFalse(FlwDefinitionService.requiresAssignee(node, "apply"), eventType);
        }
    }

    @Test
    void manualApprovalStillRequiresAssignee() {
        FlowNode approval = new FlowNode()
            .setNodeType(NodeType.BETWEEN.getKey())
            .setNodeCode("approve");
        assertTrue(FlwDefinitionService.requiresAssignee(approval, "apply"));
        assertFalse(FlwDefinitionService.requiresAssignee(approval, "approve"));
    }

    @Test
    void serviceTaskDoesNotRequireAssignee() {
        FlowNode service = new FlowNode()
            .setNodeType(NodeType.SERVICE.getKey())
            .setNodeCode("service");
        assertFalse(FlwDefinitionService.requiresAssignee(service, "apply"));
    }
}
