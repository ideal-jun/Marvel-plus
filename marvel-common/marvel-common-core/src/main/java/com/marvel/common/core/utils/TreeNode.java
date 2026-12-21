package com.marvel.common.core.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** 维护前端树节点的扁平 JSON 格式，叶子节点省略 children。 */
@SuppressWarnings("unchecked")
public final class TreeNode<K> extends LinkedHashMap<String, Object> {
    public K getId() { return (K) get("id"); }
    public K getParentId() { return (K) get("parentId"); }
    public String getName() { return (String) get("label"); }
    public int getWeight() { return get("weight") instanceof Number n ? n.intValue() : 0; }
    public List<TreeNode<K>> getChildren() { return (List<TreeNode<K>>) get("children"); }
    public boolean hasChild() { return getChildren() != null && !getChildren().isEmpty(); }

    public TreeNode<K> setId(K id) { put("id", id); return this; }
    public TreeNode<K> setParentId(K id) { put("parentId", id); return this; }
    public TreeNode<K> setName(String name) { put("label", name); return this; }
    public TreeNode<K> setWeight(Number weight) { put("weight", weight); return this; }
    public TreeNode<K> setChildren(List<TreeNode<K>> children) { put("children", children); return this; }
    public TreeNode<K> putExtra(String key, Object value) { put(key, value); return this; }

    void addChild(TreeNode<K> child) {
        if (getChildren() == null) setChildren(new ArrayList<>());
        getChildren().add(child);
    }
}
