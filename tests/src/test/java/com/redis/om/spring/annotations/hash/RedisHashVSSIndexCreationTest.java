package com.redis.om.spring.annotations.hash;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.jedis.JedisConnectionFactory;

import com.redis.om.spring.AbstractBaseEnhancedRedisTest;
import com.redis.om.spring.fixtures.hash.model.HashWithVectors;
import com.redis.om.spring.fixtures.hash.repository.HashWithVectorsRepository;

import redis.clients.jedis.RedisClient;
import redis.clients.jedis.UnifiedJedis;
import redis.clients.jedis.args.SortingOrder;
import redis.clients.jedis.search.Document;
import redis.clients.jedis.search.FTSearchParams;

class RedisHashVSSIndexCreationTest extends AbstractBaseEnhancedRedisTest {
  private static final String INDEX = HashWithVectors.class.getName() + "Idx";
  @Autowired
  HashWithVectorsRepository repository;
  @Autowired
  JedisConnectionFactory jedisConnectionFactory;
  private UnifiedJedis jedis;
  private HashWithVectors hwv1;

  @BeforeEach
  void cleanUp() {
    repository.deleteAll();
    hwv1 = repository.save(HashWithVectors.of("aaaaaaaa", "aaaaaaaa", "aaaaaaaa", "aaaaaaaa"));
    repository.save(HashWithVectors.of("aaaabaaa", "aaaabaaa", "aaaabaaa", "aaaabaaa"));
    repository.save(HashWithVectors.of("aaaaabaa", "aaaaabaa", "aaaaabaa", "aaaaabaa"));

    jedis = RedisClient.builder().poolConfig(Objects.requireNonNull(jedisConnectionFactory.getPoolConfig())).hostAndPort(
        jedisConnectionFactory.getHostName(), jedisConnectionFactory.getPort()).build();
  }

  @Test
  void testFlatVectorFieldIndexCreationWithVectorIndexed() {
    FTSearchParams searchParams = FTSearchParams.searchParams().addParam("vec", "aaaaaaaa").sortBy("__flat_score",
        SortingOrder.ASC).returnFields("__flat_score").dialect(2);

    Document doc1 = jedis.ftSearch(INDEX, "*=>[KNN 2 @flat $vec]", searchParams).getDocuments().get(0);

    assertThat(doc1.getId()).isEqualTo(HashWithVectors.class.getName() + ":" + hwv1.getId());
    assertThat(doc1.get("__flat_score")).isEqualTo("0");
  }

  @Test
  void testHNSWVectorFieldIndexCreationWithVectorIndexed() {
    FTSearchParams searchParams = FTSearchParams.searchParams().addParam("vec", "aaaaaaaa").sortBy("__hnsw_score",
        SortingOrder.ASC).returnFields("__hnsw_score").dialect(2);

    Document doc1 = jedis.ftSearch(INDEX, "*=>[KNN 2 @hnsw $vec]", searchParams).getDocuments().get(0);

    assertThat(doc1.getId()).isEqualTo(HashWithVectors.class.getName() + ":" + hwv1.getId());
    assertThat(doc1.get("__hnsw_score")).isEqualTo("0");
  }

  @Test
  void testFlatVectorFieldIndexCreationWithIndexed() {
    FTSearchParams searchParams = FTSearchParams.searchParams().addParam("vec", "aaaaaaaa").sortBy("__flat2_score",
        SortingOrder.ASC).returnFields("__flat2_score").dialect(2);

    Document doc1 = jedis.ftSearch(INDEX, "*=>[KNN 2 @flat2 $vec]", searchParams).getDocuments().get(0);

    assertThat(doc1.getId()).isEqualTo(HashWithVectors.class.getName() + ":" + hwv1.getId());
    assertThat(doc1.get("__flat2_score")).isEqualTo("0");
  }

  @Test
  void testHNSWVectorFieldIndexCreationWithIndexed() {
    FTSearchParams searchParams = FTSearchParams.searchParams().addParam("vec", "aaaaaaaa").sortBy("__hnsw2_score",
        SortingOrder.ASC).returnFields("__hnsw2_score").dialect(2);

    Document doc1 = jedis.ftSearch(INDEX, "*=>[KNN 2 @hnsw2 $vec]", searchParams).getDocuments().get(0);

    assertThat(doc1.getId()).isEqualTo(HashWithVectors.class.getName() + ":" + hwv1.getId());
    assertThat(doc1.get("__hnsw2_score")).isEqualTo("0");
  }
}
