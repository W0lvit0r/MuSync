package org.wolvitor.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Spring runs an @Autowired method with no parameters once, while it builds
// the bean. A stray annotation left behind by a deleted field (as happened to
// CampaignService.getAllCampaigns) turns a plain service method into startup
// code -- outside any transaction, so it crashed the boot with a
// LazyInitializationException on a database that had campaigns.
class AutowiredMethodsTest {

    @Test
    void noBeanHasAnAutowiredMethodWithoutParameters() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Component.class));
        List<String> offenders = new ArrayList<>();
        for (BeanDefinition bean : scanner.findCandidateComponents("org.wolvitor")) {
            Class<?> type = Class.forName(bean.getBeanClassName());
            for (Method method : type.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Autowired.class) && method.getParameterCount() == 0) {
                    offenders.add(type.getSimpleName() + "." + method.getName() + "()");
                }
            }
        }
        assertThat(offenders).as("@Autowired methods without parameters").isEmpty();
    }
}
