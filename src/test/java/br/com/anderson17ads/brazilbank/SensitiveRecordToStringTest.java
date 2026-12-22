package br.com.anderson17ads.brazilbank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A record prints every component in its toString(). Passwords, tokens, CPFs and e-mails must not reach a log, so every
 * record of the application with one of them must write its own toString(). This test finds the records by itself:
 * a new one is checked without anyone remembering to add it here.
 */
class SensitiveRecordToStringTest {
    private static final String BASE_PACKAGE = "br.com.anderson17ads.brazilbank";

    /** Component names that always hold sensitive data. */
    private static final Set<String> SENSITIVE_NAMES = Set.of(
            "password", "currentPassword", "newPassword", "accessToken", "refreshToken", "document", "email"
    );

    /** Components whose name says nothing, but whose value is a secret. */
    private static final Set<String> SENSITIVE_COMPONENTS = Set.of("AccessToken.value");

    @Test
    void shouldFindTheRecordsOfTheApplication() throws Exception {
        assertThat(applicationRecords()).hasSizeGreaterThan(30);
    }

    @Test
    void shouldHideSensitiveComponentsWhenARecordBecomesText() throws Exception {
        // given every record of the application, filled with recognizable values
        Map<String, String> leaks = new HashMap<>();
        for (Class<?> type : applicationRecords()) {
            List<String> sensitive = sensitiveComponents(type);
            if (sensitive.isEmpty()) {
                continue;
            }

            // when
            String text = instanceWithMarkers(type).toString();

            // then none of the sensitive values appears
            List<String> leaked = sensitive.stream().filter(name -> text.contains(marker(name))).toList();
            if (!leaked.isEmpty()) {
                leaks.put(type.getSimpleName(), String.join(", ", leaked));
            }
        }
        assertThat(leaks).as("records whose toString() shows sensitive components").isEmpty();
    }

    private static List<Class<?>> applicationRecords() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(Record.class));
        List<Class<?>> records = new ArrayList<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(BASE_PACKAGE)) {
            Class<?> type = Class.forName(candidate.getBeanClassName());
            if (!type.getName().contains("Test")) {
                records.add(type);
            }
        }
        return records;
    }

    private static List<String> sensitiveComponents(Class<?> type) {
        return Arrays.stream(type.getRecordComponents())
                .filter(component -> component.getType() == String.class)
                .map(RecordComponent::getName)
                .filter(name -> SENSITIVE_NAMES.contains(name)
                        || SENSITIVE_COMPONENTS.contains(type.getSimpleName() + "." + name))
                .toList();
    }

    /** Text components get "marker-<name>"; everything else gets its empty value. */
    private static Object instanceWithMarkers(Class<?> type) throws ReflectiveOperationException {
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        Object[] values = Arrays.stream(components).map(SensitiveRecordToStringTest::valueFor).toArray();
        Constructor<?> constructor = type.getDeclaredConstructor(types);
        return constructor.newInstance(values);
    }

    private static Object valueFor(RecordComponent component) {
        Class<?> type = component.getType();
        if (type == String.class) {
            return marker(component.getName());
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == boolean.class) {
            return false;
        }
        return null;
    }

    private static String marker(String name) {
        return "marker-" + name;
    }
}
