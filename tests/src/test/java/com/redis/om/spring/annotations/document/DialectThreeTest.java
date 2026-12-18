package com.redis.om.spring.annotations.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.jedis.JedisConnectionFactory;

import com.redis.om.spring.AbstractBaseDocumentTest;
import com.redis.om.spring.fixtures.document.model.TestResultRedisModel;
import com.redis.om.spring.fixtures.document.repository.TestResultRedisRepository;
import com.redis.om.spring.search.stream.EntityStream;

import redis.clients.jedis.RedisClient;
import redis.clients.jedis.UnifiedJedis;

class DialectThreeTest extends AbstractBaseDocumentTest {

  @Autowired
  TestResultRedisRepository testResultRedisRepository;

  @Autowired
  JedisConnectionFactory jedisConnectionFactory;

  @Autowired
  EntityStream es;

  private UnifiedJedis jedis;

  @BeforeEach
  void cleanUp() {
    flushSearchIndexFor(TestResultRedisModel.class);

    if (testResultRedisRepository.count() == 0) {
      testResultRedisRepository.save(TestResultRedisModel.of(123L, "123-123-123-123-123",
          "9_TNR290INP\\-WEE2024011124\\.xml", "REJECTED"));
      testResultRedisRepository.save(TestResultRedisModel.of(456L, "456-456-456-456-456",
          "8_TNR290INP\\-WEE2024011124\\.xml", "ACCEPTED"));
    }

    jedis = RedisClient.builder().poolConfig(Objects.requireNonNull(jedisConnectionFactory.getPoolConfig())).hostAndPort(
        jedisConnectionFactory.getHostName(), jedisConnectionFactory.getPort()).build();
  }

  @Test
  void testDialect3() {
    var results = testResultRedisRepository.findAllByFilenameIs("9_TNR290INP\\-WEE2024011124\\.xml");
    assertThat(results).hasSize(1);
    var result = results.iterator().next();
    assertThat(result.getUuid()).isEqualTo("123-123-123-123-123");
  }
}
