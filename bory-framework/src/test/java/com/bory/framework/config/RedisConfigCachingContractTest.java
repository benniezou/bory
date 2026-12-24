package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.cache.annotation.CachingConfigurerSupport;

/**
 * START-02-03：仓库未使用 Spring Cache 注解，不得保留空转 @EnableCaching/CachingConfigurerSupport；
 * 后续若启用缓存注解，必须先配套显式 CacheManager 与序列化回归测试，本门禁会拦截隐式启用。
 */
class RedisConfigCachingContractTest
{
    @Test
    void redisConfigDoesNotEnableCachingImplicitly()
    {
        assertNotEquals(CachingConfigurerSupport.class, RedisConfig.class.getSuperclass(),
                "RedisConfig 不应继承 CachingConfigurerSupport");
        assertFalse(RedisConfig.class.isAnnotationPresent(
                        org.springframework.cache.annotation.EnableCaching.class),
                "RedisConfig 不应声明 @EnableCaching（仓库无 @Cacheable/@CacheEvict 使用）");
    }

    @Test
    void noImplicitSpringCacheAnnotationsWithoutCacheManager() throws IOException
    {
        Path root = locateRepoRoot();
        List<Path> violations;
        try (Stream<Path> stream = Files.walk(root))
        {
            violations = stream.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> path.toString().replace('\\', '/').contains("/src/main/java/"))
                    .filter(path -> {
                        try
                        {
                            String content = Files.readString(path);
                            return content.contains("@EnableCaching")
                                    || content.contains("@Cacheable")
                                    || content.contains("@CachePut")
                                    || content.contains("@CacheEvict")
                                    || content.contains("@Caching");
                        }
                        catch (IOException e)
                        {
                            throw new IllegalStateException(e);
                        }
                    })
                    .toList();
        }
        if (!violations.isEmpty())
        {
            fail("发现未配套 CacheManager 的 Spring Cache 注解（START-02-03）：" + violations);
        }
    }

    private static Path locateRepoRoot()
    {
        Path current = Path.of("").toAbsolutePath();
        while (current != null)
        {
            if (Files.isDirectory(current.resolve("bory-dms"))
                    && Files.isRegularFile(current.resolve("pom.xml")))
            {
                return current;
            }
            current = current.getParent();
        }
        return fail("未找到 BORY 仓库根目录");
    }
}
