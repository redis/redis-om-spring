package com.redis.om.spring.issues;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.mapping.RedisMappingContext;

import com.redis.om.spring.RedisModulesConfiguration;
import com.redis.om.spring.mapping.RedisEnhancedMappingContext;
import com.redis.om.spring.ops.RedisModulesOperations;
import com.redis.om.spring.ops.json.JSONOperations;
import com.redis.om.spring.ops.pds.BloomOperations;
import com.redis.om.spring.ops.pds.CountMinSketchOperations;
import com.redis.om.spring.ops.pds.CuckooFilterOperations;

/**
 * The cache manager Redis OM Spring uses internally to resolve references must not
 * take the place of, or compete with, the cache manager of the application.
 */
class Issue781CacheManagerConflictTest {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner().withUserConfiguration(
      MockRedisConfig.class).withConfiguration(AutoConfigurations.of(RedisModulesConfiguration.class));

  @Test
  void autoConfiguredCacheManagerIsNotDisabled() {
    contextRunner.withConfiguration(AutoConfigurations.of(ConditionalCacheConfig.class)).run(context -> {
      assertThat(context).hasNotFailed().hasBean("cacheManager");
      assertThat(context.getBean(CacheManager.class)).isSameAs(context.getBean("cacheManager"));
    });
  }

  @Test
  void applicationCacheManagerIsInjectedAndUsedByCacheable() {
    contextRunner.withUserConfiguration(ApplicationCacheConfig.class).run(context -> {
      assertThat(context).hasNotFailed();
      CacheManager applicationCacheManager = context.getBean("applicationCacheManager", CacheManager.class);
      assertThat(context.getBean(CacheManagerConsumer.class).cacheManager).isSameAs(applicationCacheManager);

      context.getBean(GreetingService.class).greet("redis");

      assertThat(applicationCacheManager.getCache("greetings").get("redis", String.class)).isEqualTo("Hello redis");
      assertThat(context.getBean("redisOMCacheManager", CacheManager.class).getCacheNames()).isEmpty();
    });
  }

  @Test
  void internalCacheManagerIsStillAvailableByName() {
    contextRunner.run(context -> assertThat(context.getBean("redisOMCacheManager", CacheManager.class)).isInstanceOf(
        ConcurrentMapCacheManager.class));
  }

  /** Backs off in the same way as the cache auto-configuration of Spring Boot. */
  @Configuration(
      proxyBeanMethods = false
  )
  static class ConditionalCacheConfig {

    @Bean
    @ConditionalOnMissingBean(
      CacheManager.class
    )
    CacheManager cacheManager() {
      return new ConcurrentMapCacheManager();
    }
  }

  @Configuration(
      proxyBeanMethods = false
  )
  @EnableCaching
  static class ApplicationCacheConfig {

    @Bean
    CacheManager applicationCacheManager() {
      return new ConcurrentMapCacheManager();
    }

    @Bean
    CacheManagerConsumer cacheManagerConsumer() {
      return new CacheManagerConsumer();
    }

    @Bean
    GreetingService greetingService() {
      return new GreetingService();
    }
  }

  static class CacheManagerConsumer {
    @Autowired
    CacheManager cacheManager;
  }

  static class GreetingService {
    @Cacheable(
      "greetings"
    )
    public String greet(String name) {
      return "Hello " + name;
    }
  }

  @Configuration(
      proxyBeanMethods = false
  )
  static class MockRedisConfig {

    @Bean
    static BeanFactoryPostProcessor lazyInitPostProcessor() {
      return beanFactory -> {
        for (String beanName : beanFactory.getBeanDefinitionNames()) {
          BeanDefinition beanDefinition = beanFactory.getBeanDefinition(beanName);
          // The cache interceptor is only active if it is initialized eagerly.
          if (beanDefinition.getRole() != BeanDefinition.ROLE_INFRASTRUCTURE) {
            beanDefinition.setLazyInit(true);
          }
        }
      };
    }

    @Bean
    RedisModulesOperations<?> redisModulesOperations() {
      RedisModulesOperations<?> redisModulesOperations = mock(RedisModulesOperations.class);
      when(redisModulesOperations.opsForJSON()).thenReturn(mock(JSONOperations.class));
      when(redisModulesOperations.opsForBloom()).thenReturn(mock(BloomOperations.class));
      when(redisModulesOperations.opsForCuckoFilter()).thenReturn(mock(CuckooFilterOperations.class));
      when(redisModulesOperations.opsForCountMinSketch()).thenReturn(mock(CountMinSketchOperations.class));
      return redisModulesOperations;
    }

    @Bean(
        name = "redisEnhancedMappingContext"
    )
    RedisMappingContext redisMappingContext() {
      return new RedisEnhancedMappingContext();
    }
  }
}
