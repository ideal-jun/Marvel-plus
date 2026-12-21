package com.marvel.common.core.utils;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 构建系统树
 *
 * @author junge
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class TreeBuildUtils {

    /**
     * 按父 ID 分组后由调用方关联子节点，未匹配时返回空列表
     *
     * @param items      节点列表项
     * @param parentId   父节点ID
     * @param classifier 父 ID 提取函数
     * @param action     子节点关联操作
     * @param <K>        节点ID的类型
     * @param <T>        输入节点的类型
     * @return 构建好的树形结构列表
     */
    public static <K, T> List<T> build(List<T> items, K parentId, Function<T, K> classifier, BiConsumer<T, Map<K, List<T>>> action) {
        if (CollectionUtils.isEmpty(items)) return new ArrayList<>();
        Map<K, List<T>> groups = StreamUtils.groupByKey(items, classifier);
        items.stream().filter(Objects::nonNull).forEach(item -> action.accept(item, groups));
        return groups.getOrDefault(parentId, new ArrayList<>());
    }

    /**
     * 自动识别父节点为空或不在列表中的根节点，不依赖输入顺序。
     *
     * @param <T>        输入节点的类型
     * @param <K>        节点ID的类型
     * @param list       节点列表，其中包含了要构建树形结构的所有节点
     * @param nodeParser 解析器，用于将输入节点转换为树节点
     * @return 构建好的树形结构列表
     */
    public static <T, K> List<TreeNode<K>> build(List<T> list, BiConsumer<T, TreeNode<K>> nodeParser) {
        return assemble(list, null, true, nodeParser);
    }

    /**
     * 仅以父 ID 匹配指定值的节点为根，忽略其他独立分支。
     *
     * @param <T>        输入节点的类型
     * @param <K>        节点ID的类型
     * @param parentId   顶级节点
     * @param list       节点列表，其中包含了要构建树形结构的所有节点
     * @param nodeParser 解析器，用于将输入节点转换为树节点
     * @return 构建好的树形结构列表
     */
    public static <T, K> List<TreeNode<K>> build(List<T> list, K parentId, BiConsumer<T, TreeNode<K>> nodeParser) {
        return assemble(list, parentId, false, nodeParser);
    }

    /** 每项只解析一次，先索引全部节点，再按权重稳定排序并挂接子节点。 */
    private static <T, K> List<TreeNode<K>> assemble(List<T> list, K parentId, boolean autoRoots,
                                                      BiConsumer<T, TreeNode<K>> nodeParser) {
        if (CollectionUtils.isEmpty(list)) return new ArrayList<>();
        Map<K, TreeNode<K>> nodes = new LinkedHashMap<>();
        for (T item : list) {
            if (item == null) continue;
            TreeNode<K> node = new TreeNode<>();
            nodeParser.accept(item, node);
            if (node.getId() == null) throw new IllegalArgumentException("树节点 ID 不能为空");
            if (nodes.putIfAbsent(node.getId(), node) != null) {
                throw new IllegalArgumentException("树节点 ID 重复：" + node.getId());
            }
        }
        List<TreeNode<K>> roots = new ArrayList<>();
        nodes.values().stream().sorted(Comparator.comparingInt(TreeNode::getWeight)).forEach(node -> {
            TreeNode<K> parent = nodes.get(node.getParentId());
            if (autoRoots ? parent == null : Objects.equals(parentId, node.getParentId())) {
                roots.add(node);
            } else if (parent != null) {
                parent.addChild(node);
            }
        });
        return roots;
    }

    /**
     * 先填入节点 ID 和父 ID，再调用解析器补充属性。每个节点只解析一次。
     *
     * @param list        原始数据列表
     * @param getId       获取节点 ID 的方法引用，例如：node -> node.getId()
     * @param getParentId 获取节点父级 ID 的方法引用，例如：node -> node.getParentId()
     * @param parser      树节点属性映射器，用于将原始节点 T 转为 TreeNode 节点
     * @param <T>         原始数据类型（如实体类、DTO 等）
     * @param <K>         节点 ID 类型（如 Long、String）
     * @return 构建完成的树形结构（可能包含多个顶级根节点）
     */
    public static <T, K> List<TreeNode<K>> buildMultiRoot(List<T> list, Function<T, K> getId, Function<T, K> getParentId, BiConsumer<T, TreeNode<K>> parser) {
        return build(list, (item, node) -> {
            node.setId(getId.apply(item)).setParentId(getParentId.apply(item));
            parser.accept(item, node);
        });
    }

    /**
     * 获取节点列表中所有节点的叶子节点
     *
     * @param <K>   节点ID的类型
     * @param nodes 节点列表
     * @return 包含所有叶子节点的列表
     */
    public static <K> List<TreeNode<K>> getLeafNodes(List<TreeNode<K>> nodes) {
        if (CollectionUtils.isEmpty(nodes)) {
            return new ArrayList<>();
        }
        return nodes.stream()
            .flatMap(TreeBuildUtils::extractLeafNodes)
            .collect(Collectors.toList());
    }

    /**
     * 构建树节点路径 Map：路径为 key，节点为 value
     *
     * @param trees       树结构
     * @param joiner      拼接符 / - _
     * @param fieldGetter 路径拼接字段（TreeNode::getName / TreeNode::getId）
     * @return Map<拼接路径, 原始TreeNode节点>
     */
    public static <K> Map<String, TreeNode<K>> buildTreeNodeMap(List<TreeNode<K>> trees, String joiner, Function<TreeNode<K>, CharSequence> fieldGetter) {
        Map<String, TreeNode<K>> nodeMap = new LinkedHashMap<>();
        doBuildTreeNodeMap(trees, "", joiner, fieldGetter, nodeMap);
        return nodeMap;
    }

    /**
     * 获取指定节点下的所有叶子节点
     *
     * @param <K>  节点ID的类型
     * @param node 要查找叶子节点的根节点
     * @return 包含所有叶子节点的列表
     */
    private static <K> Stream<TreeNode<K>> extractLeafNodes(TreeNode<K> node) {
        if (!node.hasChild()) {
            return Stream.of(node);
        } else {
            // 递归调用，获取所有子节点的叶子节点
            return node.getChildren().stream()
                .flatMap(TreeBuildUtils::extractLeafNodes);
        }
    }

    /**
     * 递归构建【路径为key，节点为value】的Map
     * <p>深度优先遍历树结构，将拼接好的路径作为key，原始TreeNode节点作为value</p>
     *
     * @param trees       当前层级的节点列表
     * @param parentPath  父节点已拼接好的路径
     * @param joiner      路径拼接符，如 "/"、"-"、"_"
     * @param fieldGetter 用于拼接路径的节点字段获取器
     * @param nodeMap     存放最终结果的有序Map（路径->TreeNode节点）
     * @param <K>         树节点ID的类型
     */
    private static <K> void doBuildTreeNodeMap(List<TreeNode<K>> trees, String parentPath, String joiner, Function<TreeNode<K>, CharSequence> fieldGetter, Map<String, TreeNode<K>> nodeMap) {
        if (CollectionUtils.isEmpty(trees)) {
            return;
        }
        for (TreeNode<K> tree : trees) {
            CharSequence field = fieldGetter.apply(tree);
            if (StringUtils.isEmpty(field)) {
                continue;
            }
            // 拼接路径作为 KEY
            String currentPath = StringUtils.isEmpty(parentPath) ? field.toString() : parentPath + joiner + field;
            // 路径 = key，节点 = value
            nodeMap.put(currentPath, tree);
            // 递归子节点
            doBuildTreeNodeMap(tree.getChildren(), currentPath, joiner, fieldGetter, nodeMap);
        }
    }

}
