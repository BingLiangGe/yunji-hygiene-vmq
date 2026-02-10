package com.yunji.common.cache;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * @author : peter-zhu
 * @date : 2025/9/26 12:01
 * @description : TODO
 **/
public class DeviceCache {

    private static final Cache<String, Boolean> sleepCache = CacheBuilder.newBuilder()
            .maximumSize(100000)
            .expireAfterAccess(120, TimeUnit.DAYS)
            .build();

    public static void putSleep(String imei) {
        sleepCache.put(imei, true);
    }

    public static void removeSleep(String imei) {
        sleepCache.invalidate(imei);
    }

    public static Boolean isSleep(String imei) {
        return Optional.ofNullable(sleepCache.getIfPresent(imei)).orElse(false);

    }

}
