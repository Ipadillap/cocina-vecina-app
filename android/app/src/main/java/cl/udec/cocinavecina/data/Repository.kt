package cl.udec.cocinavecina.data

import cl.udec.cocinavecina.BuildConfig
import cl.udec.cocinavecina.data.network.CocinaVecinaApi
import cl.udec.cocinavecina.data.network.Problem
import cl.udec.cocinavecina.data.network.UploadRequest
import cl.udec.cocinavecina.data.session.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Response
import kotlin.coroutines.cancellation.CancellationException

class Repository(
    val api: CocinaVecinaApi,
    val session: SessionStore,
    private val plainClient: OkHttpClient,
    private val authClient: OkHttpClient,
    private val json: Json,
) {
    suspend fun <T> call(block: suspend CocinaVecinaApi.() -> T): Result<T> =
        try {
            val result = api.block()
            // Retrofit no lanza con 4xx/5xx en `Response<T>`: se convierte en error para que nunca pase como éxito.
            if (result is Response<*> && !result.isSuccessful) throw HttpException(result)
            Result.success(result)
        } catch (e: HttpException) {
            if (e.code() == 401 && session.currentToken != null) session.clear()
            val body = e.response()?.errorBody()?.string()
            val problem = body?.let { runCatching { json.decodeFromString(Problem.serializer(), it) }.getOrNull() }
            Result.failure(ApiError.from(e.code(), problem))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(ApiError(0, "Sin conexión con el servidor"))
        }

    /** Para endpoints que responden sin cuerpo: Retrofit no lanza con 4xx/5xx en `Response<Unit>`, así que se convierte en error. */
    suspend fun callEmpty(block: suspend CocinaVecinaApi.() -> Response<Unit>): Result<Unit> =
        call {
            val response = block()
            if (!response.isSuccessful) throw HttpException(response)
        }

    fun absoluteUrl(url: String?): String? = url?.let { if (it.startsWith("/")) BuildConfig.API_URL + it else it }

    suspend fun uploadPhoto(jpeg: ByteArray): Result<String> =
        call { prepareUpload(UploadRequest("image/jpeg")) }
            .mapCatching { destination ->
                // La API falsa no tiene servidor de fotos: solo devuelve la clave.
                if (!BuildConfig.USE_FAKE_API) withContext(Dispatchers.IO) {
                    val url = absoluteUrl(destination.url)!!
                    val client = if (url.startsWith(BuildConfig.API_URL)) authClient else plainClient
                    val put =
                        Request.Builder()
                            .url(url)
                            .put(jpeg.toRequestBody(destination.contentType.toMediaType()))
                            .build()
                    client.newCall(put).execute().use { r ->
                        if (!r.isSuccessful) throw ApiError(r.code, "No se pudo subir la foto")
                    }
                }
                destination.key
            }
}

class ApiError(
    val code: Int,
    override val message: String,
    val details: List<String> = emptyList(),
) : Exception(message) {
    fun fieldError(field: String): String? =
        details.firstOrNull { it.startsWith("$field: ") }?.removePrefix("$field: ")

    fun otherErrors(vararg fields: String): List<String> =
        details
            .filterNot { detail -> fields.any { detail.startsWith("$it: ") } }
            .map { it.replaceFirst(FIELD_PREFIX, "") }

    companion object {
        private val FIELD_PREFIX = Regex("^[A-Za-z][A-Za-z0-9_.]*: ")

        fun from(
            code: Int,
            problem: Problem?,
        ): ApiError {
            val details = problem?.detail.orEmpty().filter { it.isNotBlank() }
            val message =
                details
                    .joinToString(" ") { it.replaceFirst(FIELD_PREFIX, "") }
                    .ifBlank { problem?.title ?: "Error $code" }
            return ApiError(code, message, details)
        }
    }
}
