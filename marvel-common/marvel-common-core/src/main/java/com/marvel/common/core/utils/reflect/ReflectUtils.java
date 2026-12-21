package com.marvel.common.core.utils.reflect;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 反射工具类. 提供调用getter/setter方法, 访问私有变量, 调用私有方法, 获取泛型类型Class, 被AOP过的真实类等工具函数.
 *
 * @author Lion Li
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ReflectUtils {

    @SuppressWarnings("unchecked")
    public static <T> T invokeGetter(Object bean, String path) {
        return (T) PropertyAccessorFactory.forBeanPropertyAccess(bean).getPropertyValue(path);
    }

    public static void invokeSetter(Object bean, String path, Object value) {
        PropertyAccessorFactory.forBeanPropertyAccess(bean).setPropertyValue(path, value);
    }

    public static Field[] getFields(Class<?> type, Predicate<Field> filter) {
        List<Field> fields = new ArrayList<>();
        ReflectionUtils.doWithFields(type, fields::add, filter::test);
        return fields.toArray(Field[]::new);
    }

    public static Field[] getFields(Class<?> type) {
        return getFields(type, field -> true);
    }

    public static Field getField(Class<?> type, String name) {
        Field field = ReflectionUtils.findField(type, name);
        if (field == null) throw new IllegalArgumentException("找不到属性 " + name);
        ReflectionUtils.makeAccessible(field);
        return field;
    }

    public static Object getFieldValue(Object bean, String name) {
        return ReflectionUtils.getField(getField(bean.getClass(), name), bean);
    }

    public static Object getStaticFieldValue(Field field) {
        return ReflectionUtils.getField(field, null);
    }

    public static void setFieldValue(Object bean, String name, Object value) {
        ReflectionUtils.setField(getField(bean.getClass(), name), bean, value);
    }
}
