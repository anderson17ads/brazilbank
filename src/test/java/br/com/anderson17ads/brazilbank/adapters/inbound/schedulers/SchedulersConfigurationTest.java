package br.com.anderson17ads.brazilbank.adapters.inbound.schedulers;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.classreading.CachingMetadataReaderFactory;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The integration tests turn every scheduler off, to run the jobs themselves: a scheduler switched off by a mistake in
 * application.yml would pass all of them. This reads the real file and checks that each one is on and has its timing.
 */
class SchedulersConfigurationTest {

    @Test
    void shouldTurnOnEverySchedulerAndGiveItsTimingInTheApplicationFile() throws Exception {
        // given
        PropertySourcesPropertyResolver properties = applicationProperties();
        List<Class<?>> schedulers = schedulers();

        // then
        assertThat(schedulers).isNotEmpty();
        for (Class<?> scheduler : schedulers) {
            String enabled = scheduler.getAnnotation(ConditionalOnProperty.class).value()[0];
            assertThat(properties.getProperty(enabled)).as(enabled + " of " + scheduler.getSimpleName()).isEqualTo("true");
            for (Method method : scheduler.getDeclaredMethods()) {
                Scheduled scheduled = method.getAnnotation(Scheduled.class);
                if (scheduled != null) {
                    // Fails on a placeholder that application.yml does not define
                    properties.resolveRequiredPlaceholders(scheduled.initialDelayString() + scheduled.fixedDelayString()
                            + scheduled.cron());
                }
            }
        }
    }

    /**
     * Every class of this package with {@code @ConditionalOnProperty}, so a new scheduler is checked without being
     * added here. Read without Spring's component scan, which would itself drop the classes whose condition is off.
     */
    private static List<Class<?>> schedulers() throws Exception {
        String pattern = "classpath*:" + SchedulersConfigurationTest.class.getPackageName().replace('.', '/') + "/*.class";
        MetadataReaderFactory readers = new CachingMetadataReaderFactory();
        List<Class<?>> classes = new ArrayList<>();
        for (Resource resource : new PathMatchingResourcePatternResolver().getResources(pattern)) {
            AnnotationMetadata metadata = readers.getMetadataReader(resource).getAnnotationMetadata();
            if (metadata.hasAnnotation(ConditionalOnProperty.class.getName())) {
                classes.add(Class.forName(metadata.getClassName()));
            }
        }
        return classes;
    }

    private static PropertySourcesPropertyResolver applicationProperties() throws IOException {
        MutablePropertySources sources = new MutablePropertySources();
        for (PropertySource<?> source : new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"))) {
            sources.addLast(source);
        }
        return new PropertySourcesPropertyResolver(sources);
    }
}
