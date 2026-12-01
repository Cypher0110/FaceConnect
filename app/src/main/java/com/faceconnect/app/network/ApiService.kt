package com.faceconnect.app.network

import retrofit2.http.GET

/**
 * Retrofit interface for the FastAPI backend. Phase 1 only declares a health check;
 * auth, users, consent, enrollment and face search endpoints are added in Phase 2+.
 */
interface ApiService {
    @GET("health")
    suspend fun health(): Map<String, String>
}
