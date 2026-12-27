package com.sandeshkosh.app.data.ml

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class SupportedTargetLanguage(
    val displayName: String,
    val mlKitCode: String,
) {
    MARATHI("Marathi", TranslateLanguage.MARATHI),
    HINDI("Hindi", TranslateLanguage.HINDI),
    GUJARATI("Gujarati", TranslateLanguage.GUJARATI),
    TAMIL("Tamil", TranslateLanguage.TAMIL),
    KANNADA("Kannada", TranslateLanguage.KANNADA),
}

/**
 * 100% On-Device ML Kit translator. Language models are ONLY downloaded when the user
 * explicitly taps Translate on a message.
 */
@Singleton
class OnDeviceTranslator @Inject constructor() {

    suspend fun translateFromEnglish(
        text: String,
        targetLanguage: SupportedTargetLanguage = SupportedTargetLanguage.MARATHI,
        onDownloadingModel: (() -> Unit)? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        var client: Translator? = null
        try {
            if (text.isBlank()) return@withContext Result.success(text)
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(targetLanguage.mlKitCode)
                .build()
            val translator = Translation.getClient(options)
            client = translator
            onDownloadingModel?.invoke()
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions).await()
            val translated = translator.translate(text).await()
            Result.success(translated)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { client?.close() }
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
    }
}
