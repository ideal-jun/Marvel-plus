package com.marvel.common.core.utils.reflect;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.MergedAnnotations;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.Map;

/**
 * 注解工具类
 *
 * @author 秋辞未寒
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AnnotationUtils {

    public static Annotation getAnnotation(AnnotatedElement element, String name) {
        var annotation = MergedAnnotations.from(element).get(name);
        return annotation.isPresent() ? annotation.synthesize() : null;
    }

    public static <A extends Annotation> A getAnnotation(AnnotatedElement element, Class<A> type) {
        return AnnotatedElementUtils.findMergedAnnotation(element, type);
    }

    public static boolean hasAnnotation(AnnotatedElement element, Class<? extends Annotation> type) {
        return AnnotatedElementUtils.hasAnnotation(element, type);
    }

    public static boolean hasAnnotation(AnnotatedElement element, String name) {
        return AnnotatedElementUtils.isAnnotated(element, name);
    }

    public static Map<String, Object> getAnnotationValueMap(AnnotatedElement element, String name) {
        return AnnotatedElementUtils.getMergedAnnotationAttributes(element, name);
    }

    public static Map<String, Object> getAnnotationValueMap(AnnotatedElement element, Class<? extends Annotation> type) {
        return AnnotatedElementUtils.getMergedAnnotationAttributes(element, type);
    }
}
