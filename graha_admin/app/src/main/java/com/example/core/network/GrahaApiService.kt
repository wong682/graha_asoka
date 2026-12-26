package com.example.core.network

import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class ApiEnvelope<T>(
    val data: T,
    val request_id: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorBody(
    val code: String,
    val message: String
)

@JsonClass(generateAdapter = true)
data class ApiErrorEnvelope(
    val error: ApiErrorBody,
    val request_id: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminDashboardDto(
    val today_actual_revenue: Long = 0,
    val pending_bookings: Int = 0,
    val active_orders: Int = 0,
    val active_courts: Int = 0,
    val unpaid_count: Int = 0,
    val unpaid_total: Long = 0
)

@JsonClass(generateAdapter = true)
data class RejectRequest(val reason: String, val version: Int)

@JsonClass(generateAdapter = true)
data class RescheduleRequest(val court_id: String, val start_at: String, val version: Int)

@JsonClass(generateAdapter = true)
data class OrderTransitionRequest(val target: String, val version: Int, val reason: String? = null)

@JsonClass(generateAdapter = true)
data class ConfirmPaymentRequest(val amount: Long, val version: Int)

@JsonClass(generateAdapter = true)
data class ReceiptCorrectionRequest(val reason: String, val corrected_amount: Long, val version: Int)

@JsonClass(generateAdapter = true)
data class UpdateSettingsRequest(
    val opening_time: String,
    val closing_time: String,
    val hourly_rate: Long,
    val version: Int
)

@JsonClass(generateAdapter = true)
data class AvailabilityPatchRequest(val availability: String, val version: Int)

@JsonClass(generateAdapter = true)
data class RegisterDeviceRequest(val token: String, val platform: String = "android")

@JsonClass(generateAdapter = true)
data class RecoveryIssueRequest(val normalized_phone: String)

@JsonClass(generateAdapter = true)
data class RecoveryIssueResponse(val one_time_token: String, val expires_at: String)

/**
 * Retrofit contract matching Shared Backend & API Contract v3.2 (/v1).
 * Note: This client is active when the admin configures a live backend Base URL & JWT.
 * Zero secrets are hardcoded in source code.
 */
interface GrahaApiService {
    @GET("v1/admin/dashboard")
    suspend fun getDashboard(): Response<ApiEnvelope<AdminDashboardDto>>

    @POST("v1/admin/bookings/{id}/approve")
    suspend fun approveBooking(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/bookings/{id}/reject")
    suspend fun rejectBooking(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: RejectRequest
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/bookings/{id}/reschedule")
    suspend fun rescheduleBooking(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: RescheduleRequest
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/bookings/{id}/no-show")
    suspend fun markNoShow(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/bookings/{id}/start")
    suspend fun startSession(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/sessions/{id}/end")
    suspend fun endSession(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/orders/{id}/transition")
    suspend fun transitionOrder(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: OrderTransitionRequest
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/payments/{id}/confirm-onsite")
    suspend fun confirmPaymentOnSite(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: ConfirmPaymentRequest
    ): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/receipts/{id}/correct")
    suspend fun correctReceipt(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: ReceiptCorrectionRequest
    ): Response<ApiEnvelope<Map<String, Any>>>

    @PATCH("v1/admin/settings")
    suspend fun updateSettings(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: UpdateSettingsRequest
    ): Response<ApiEnvelope<Map<String, Any>>>

    @PATCH("v1/admin/products/{id}/availability")
    suspend fun patchProductAvailability(
        @Path("id") id: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: AvailabilityPatchRequest
    ): Response<ApiEnvelope<Map<String, Any>>>

    @DELETE("v1/admin/blocks/{id}")
    suspend fun deleteBlock(@Path("id") id: String): Response<ApiEnvelope<Map<String, Any>>>

    @GET("v1/admin/reports/pdf")
    suspend fun downloadReportPdf(
        @Query("from") fromDateIso: String,
        @Query("to") toDateIso: String
    ): Response<ResponseBody>

    @POST("v1/admin/devices/register")
    suspend fun registerDevice(@Body body: RegisterDeviceRequest): Response<ApiEnvelope<Map<String, Any>>>

    @POST("v1/admin/recovery/issue")
    suspend fun issueRecovery(@Body body: RecoveryIssueRequest): Response<ApiEnvelope<RecoveryIssueResponse>>
}
