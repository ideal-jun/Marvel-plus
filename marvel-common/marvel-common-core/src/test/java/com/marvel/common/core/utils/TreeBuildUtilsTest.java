package com.marvel.common.core.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("TreeBuildUtils 单元测试")
class TreeBuildUtilsTest {

    @Test
    void preservesWireKeys() {
        TreeNode<Long> leaf = tree(1L, "first").putExtra("disabled", true);
        assertEquals(Map.of("id", 1L, "label", "first", "disabled", true), leaf);
    }

    /**
     * 验证递归遍历只返回没有子节点的叶子节点。
     */
    @Test
    @DisplayName("获取树中所有叶子节点")
    void getLeafNodesShouldReturnOnlyLeaves() {
        TreeNode<Long> root = tree(1L, "root");
        TreeNode<Long> leaf = tree(2L, "leaf");
        TreeNode<Long> branch = tree(3L, "branch");
        TreeNode<Long> nestedLeaf = tree(4L, "nested");
        branch.setChildren(List.of(nestedLeaf));
        root.setChildren(List.of(leaf, branch));

        List<TreeNode<Long>> result = TreeBuildUtils.getLeafNodes(List.of(root));

        assertEquals(List.of(2L, 4L), result.stream().map(TreeNode::getId).toList());
        assertTrue(TreeBuildUtils.<Long>getLeafNodes(null).isEmpty());
    }

    /**
     * 验证树节点按照深度优先顺序生成完整路径键。
     */
    @Test
    @DisplayName("按深度优先顺序构建节点路径映射")
    void buildTreeNodeMapShouldCreateFullPaths() {
        TreeNode<Long> root = tree(1L, "root");
        TreeNode<Long> child = tree(2L, "child");
        TreeNode<Long> leaf = tree(3L, "leaf");
        child.setChildren(List.of(leaf));
        root.setChildren(List.of(child));

        Map<String, TreeNode<Long>> result = TreeBuildUtils.buildTreeNodeMap(List.of(root), "/", TreeNode::getName);

        assertEquals(List.of("root", "root/child", "root/child/leaf"), result.keySet().stream().toList());
        assertEquals(3L, result.get("root/child/leaf").getId());
    }

    /**
     * 验证不同父级来源的顶级节点可以合并为多根树。
     */
    @Test
    @DisplayName("构建包含多个顶级节点的树")
    void buildMultiRootShouldKeepAllRoots() {
        List<TestNode> nodes = List.of(
            new TestNode(1L, 0L, "root-a"),
            new TestNode(2L, 1L, "child-a"),
            new TestNode(10L, 9L, "root-b")
        );

        List<TreeNode<Long>> result = TreeBuildUtils.buildMultiRoot(nodes, TestNode::id, TestNode::parentId,
            (node, treeNode) -> treeNode.setId(node.id()).setParentId(node.parentId()).setName(node.name()));

        Set<Long> rootIds = result.stream().map(TreeNode::getId).collect(Collectors.toSet());
        assertEquals(Set.of(1L, 10L), rootIds);
        TreeNode<Long> firstRoot = result.stream().filter(tree -> tree.getId().equals(1L)).findFirst().orElseThrow();
        assertEquals(List.of(2L), firstRoot.getChildren().stream().map(TreeNode::getId).toList());
    }

    /**
     * 创建测试使用的最小树节点。
     *
     * @param id   节点 ID
     * @param name 节点名称
     * @return 树节点
     */
    private static TreeNode<Long> tree(Long id, String name) {
        TreeNode<Long> tree = new TreeNode<>();
        tree.setId(id);
        tree.setName(name);
        return tree;
    }

    private record TestNode(Long id, Long parentId, String name) {
    }

    @Test
    @DisplayName("乱序多根树只解析一次，空父节点和缺失父节点均可作为根")
    void shouldParseEachNodeOnce() {
        List<TestNode> items = List.of(new TestNode(3L, 2L, "子"), new TestNode(1L, null, "甲"),
            new TestNode(2L, 99L, "乙"), new TestNode(4L, 100L, "丙"));
        AtomicInteger calls = new AtomicInteger();
        var roots = TreeBuildUtils.buildMultiRoot(items, TestNode::id, TestNode::parentId, (item, node) -> {
            calls.incrementAndGet();
            node.setName(item.name()).setWeight(item.id() == 1L ? 1 : 0);
        });
        assertEquals(items.size(), calls.get());
        assertEquals(List.of(2L, 4L, 1L), roots.stream().map(TreeNode::getId).toList());
        assertEquals("子", roots.getFirst().getChildren().getFirst().getName());
        var explicit = TreeBuildUtils.build(items, 99L, (item, node) -> node.setId(item.id()).setParentId(item.parentId()));
        assertEquals(List.of(2L), explicit.stream().map(TreeNode::getId).toList());
        assertTrue(TreeBuildUtils.build(items, 7L, TestNode::parentId, (item, groups) -> {}).isEmpty());
    }

    @Test
    @DisplayName("拒绝缺失或重复的 ID，避免静默覆盖节点")
    void shouldRejectInvalidIds() {
        assertThrows(IllegalArgumentException.class, () -> TreeBuildUtils.build(List.of(1), (item, node) -> {}));
        assertThrows(IllegalArgumentException.class,
            () -> TreeBuildUtils.build(List.of(1, 1), (item, node) -> node.setId(item)));
    }
}
