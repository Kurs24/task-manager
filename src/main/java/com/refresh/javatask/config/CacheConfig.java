package com.refresh.javatask.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

import java.time.Duration;

@Configuration
@ConditionalOnProperty(name = "app.cache.enabled", havingValue = "true", matchIfMissing = true)
public class CacheConfig {

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory redisConnectionFactory,
                                          @Value("${app.cache.ttl:PT10M}") Duration ttl) {

        PolymorphicTypeValidator validator =
                BasicPolymorphicTypeValidator.builder().allowIfSubType("com.refresh.javatask.")
                        .allowIfSubType("java.util.").build();

        var serializer = GenericJacksonJsonRedisSerializer.builder().enableDefaultTyping(validator).build();

        RedisCacheConfiguration config =
                RedisCacheConfiguration.defaultCacheConfig().disableCachingNullValues().entryTtl(ttl)
                        .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer));

        RedisCacheWriter cacheWriter = RedisCacheWriter.create(redisConnectionFactory,
                RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);

        return RedisCacheManager.builder(cacheWriter).cacheDefaults(config).transactionAware().build();
    }
}
