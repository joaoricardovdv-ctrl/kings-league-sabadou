package com.example.data.remote

import android.content.Context
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class SupabaseSyncStatus {
    SYNCING,
    CONNECTED,
    TABLES_MISSING,
    KEY_NOT_CONFIGURED,
    OFFLINE_FALLBACK
}

class SupabaseTablesMissingException(message: String) : IOException(message)

class SupabaseHttpException(val statusCode: Int, message: String) : IOException(message)

object SupabaseSchemaTables {
    const val CONFIG = "kings_config"
    const val TEAMS = "kings_times"
    const val PLAYERS = "kings_jogadores"
    const val ROUNDS = "kings_rodadas"
    const val MATCHES = "kings_partidas"
    const val EVENTS = "kings_eventos"
    const val STORAGE_BUCKET = "kings-imagens"

    val ALL_TABLES = listOf(CONFIG, TEAMS, PLAYERS, ROUNDS, MATCHES, EVENTS)
}

class SupabaseKingsClient(
    private val baseUrl: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/'),
    private val publishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim(),
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val MAX_UPLOAD_BYTES = 8 * 1024 * 1024

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()

        fun loadEmbeddedSqlScript(context: Context): String = runCatching {
            context.resources.openRawResource(R.raw.supabase_kings_schema)
                .bufferedReader()
                .use { it.readText() }
        }.getOrDefault("")
    }

    fun isConfigured(): Boolean {
        if (!baseUrl.startsWith("https://")) return false
        if (baseUrl.toHttpUrlOrNull() == null) return false
        if (publishableKey.isBlank()) return false
        if (publishableKey.startsWith("YOUR_") || publishableKey.startsWith("MY_")) return false
        return true
    }

    suspend fun selectTable(
        table: String,
        eqFilters: Map<String, String> = emptyMap(),
        orderBy: String? = null
    ): JSONArray = withContext(Dispatchers.IO) {
        val url = buildRestUrl(table, eqFilters, orderBy, includeSelect = true)
        val request = baseRequestBuilder(url)
            .get()
            .build()
        executeForJsonArray(request)
    }

    suspend fun upsertRows(table: String, rows: JSONArray): Unit = withContext(Dispatchers.IO) {
        if (rows.length() == 0) return@withContext
        val url = buildRestUrl(table)
        val request = baseRequestBuilder(url)
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(rows.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        executeNoBody(request)
    }

    suspend fun upsertRow(table: String, row: JSONObject): Unit = withContext(Dispatchers.IO) {
        val url = buildRestUrl(table)
        val request = baseRequestBuilder(url)
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(row.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        executeNoBody(request)
    }

    suspend fun patchRows(
        table: String,
        eqFilters: Map<String, String>,
        payload: JSONObject
    ): Unit = withContext(Dispatchers.IO) {
        require(eqFilters.isNotEmpty()) { "Filtros obrigatórios para atualização segura." }
        val url = buildRestUrl(table, eqFilters)
        val request = baseRequestBuilder(url)
            .header("Prefer", "return=minimal")
            .patch(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        executeNoBody(request)
    }

    suspend fun deleteRows(
        table: String,
        eqFilters: Map<String, String>
    ): Unit = withContext(Dispatchers.IO) {
        require(eqFilters.isNotEmpty()) { "Filtros obrigatórios para exclusão segura." }
        val url = buildRestUrl(table, eqFilters)
        val request = baseRequestBuilder(url)
            .header("Prefer", "return=minimal")
            .delete()
            .build()
        executeNoBody(request)
    }

    suspend fun uploadImage(
        objectPath: String,
        bytes: ByteArray,
        contentType: String = "image/jpeg"
    ): String = withContext(Dispatchers.IO) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_UPLOAD_BYTES) {
            "Imagem inválida ou acima do limite de 8 MB."
        }
        val cleanPath = objectPath.trimStart('/')
            .replace(Regex("[^a-zA-Z0-9._/-]"), "_")
        val parsedBase = baseUrl.toHttpUrlOrNull()
            ?: throw IOException("URL do Supabase inválida.")
        val uploadUrl = parsedBase.newBuilder()
            .addPathSegment("storage")
            .addPathSegment("v1")
            .addPathSegment("object")
            .addPathSegment(SupabaseSchemaTables.STORAGE_BUCKET)
            .apply {
                cleanPath.split('/').filter { it.isNotBlank() }.forEach { addPathSegment(it) }
            }
            .build()

        val request = baseRequestBuilder(uploadUrl.toString())
            .header("x-upsert", "true")
            .post(bytes.toRequestBody(contentType.toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw SupabaseHttpException(
                    response.code,
                    "Falha no upload para ${SupabaseSchemaTables.STORAGE_BUCKET}: HTTP ${response.code} $bodyStr"
                )
            }
        }
        "$baseUrl/storage/v1/object/public/${SupabaseSchemaTables.STORAGE_BUCKET}/$cleanPath"
    }

    private fun buildRestUrl(
        table: String,
        eqFilters: Map<String, String> = emptyMap(),
        orderBy: String? = null,
        includeSelect: Boolean = false
    ): String {
        require(table in SupabaseSchemaTables.ALL_TABLES) {
            "Tabela fora do escopo isolado kings_*: $table"
        }
        val parsed = baseUrl.toHttpUrlOrNull()
            ?: throw IOException("URL do Supabase inválida.")
        val builder = parsed.newBuilder()
            .addPathSegment("rest")
            .addPathSegment("v1")
            .addPathSegment(table)
        if (includeSelect) {
            builder.addQueryParameter("select", "*")
        }
        eqFilters.forEach { (column, value) ->
            builder.addQueryParameter(column, "eq.$value")
        }
        if (!orderBy.isNullOrBlank()) {
            builder.addQueryParameter("order", orderBy)
        }
        return builder.build().toString()
    }

    private fun baseRequestBuilder(url: String): Request.Builder = Request.Builder()
        .url(url)
        .header("apikey", publishableKey)
        .header("Authorization", "Bearer $publishableKey")
        .header("Accept", "application/json")

    private fun executeForJsonArray(request: Request): JSONArray {
        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            checkErrorResponse(response.code, raw)
            return if (raw.isBlank()) JSONArray() else JSONArray(raw)
        }
    }

    private fun executeNoBody(request: Request) {
        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            checkErrorResponse(response.code, raw)
        }
    }

    private fun checkErrorResponse(code: Int, rawBody: String) {
        if (code in 200..299) return
        val isMissingRelation = code == 404 ||
            rawBody.contains("42P01", ignoreCase = true) ||
            rawBody.contains("PGRST205", ignoreCase = true) ||
            rawBody.contains("Could not find the table", ignoreCase = true) ||
            rawBody.contains("does not exist", ignoreCase = true)
        if (isMissingRelation) {
            throw SupabaseTablesMissingException("Tabelas kings_* ainda não foram criadas no Supabase.")
        }
        throw SupabaseHttpException(code, "Erro Supabase HTTP $code")
    }
}
