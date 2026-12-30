package com.refresh.javatask.cache;

import com.refresh.javatask.entity.Task;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class TaskCacheEvictor {
    private final CacheManager cacheManager;

    public void evictAfterCommit(Long id, Set<Task.Status> statuses) {
        Runnable evict = () -> {
            try {
                Cache cacheById = cacheManager.getCache(CacheNames.TASK_BY_ID);
                Cache cacheByStatus = cacheManager.getCache(CacheNames.TASK_BY_STATUS);

                if (id != null && cacheById != null) cacheById.evict(id);
                if (cacheByStatus != null) {
                    cacheByStatus.evict("ALL");
                    statuses.forEach(status -> cacheByStatus.evict(status.name()));
                }
            } catch (Exception e) {
                log.warn("Cache eviction failed", e);
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive() &&
                TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evict.run();
                }
            });
        } else {
            evict.run();
        }
    }
}
