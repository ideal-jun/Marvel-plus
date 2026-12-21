package com.marvel.common.core.utils;

import org.springframework.beans.BeanUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** 同名同类型属性的浅复制，适用于未生成映射器的可变 DTO。 */
public final class BeanCopies {
    private BeanCopies() {}

    public static <T> T copy(Object source, Class<T> target) {
        if (source == null) return null;
        T result = BeanUtils.instantiateClass(target);
        BeanUtils.copyProperties(source, result);
        return result;
    }

    public static <T> List<T> copyList(Collection<?> source, Class<T> target) {
        if (source == null) return null;
        List<T> result = new ArrayList<>(source.size());
        for (Object item : source) result.add(copy(item, target));
        return result;
    }
}
