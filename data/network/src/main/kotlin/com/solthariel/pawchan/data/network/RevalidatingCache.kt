package com.solthariel.pawchan.data.network

import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.util.concurrent.TimeUnit

/**
 * Клиент для фоновых проверок: каждый ответ на GET хранится на диске, а следующий запрос к тому же адресу идёт с
 * `If-None-Match` или `If-Modified-Since`. Не изменившийся тред стоит одного ответа 304 без тела, а потребители
 * получают тот же полный ответ, что и раньше. Без валидаторов в ответе сервера ничего не меняется.
 */
fun OkHttpClient.withRevalidatingCache(cache: Cache): OkHttpClient =
    newBuilder()
        .cache(cache)
        .addInterceptor(RevalidationInterceptor)
        .build()

/** `max-age=0` запрещает отдавать ответ из кэша по эвристической свежести: тред всегда сверяется с сервером. */
internal object RevalidationInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "GET" || request.header("Cache-Control") != null) return chain.proceed(request)
        val revalidate = CacheControl.Builder().maxAge(0, TimeUnit.SECONDS).build()
        return chain.proceed(request.newBuilder().cacheControl(revalidate).build())
    }
}
