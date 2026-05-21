package com.example.aiassistantapp.data.embeddings

import kotlin.math.sqrt

/**
 * Converts server JSON number arrays (Gson deserializes as [Double]) into a packed [FloatArray]
 * suitable for Room storage and cosine similarity.
 */
fun List<Double>.toFloatArrayFromDoubles(): FloatArray {
    val out = FloatArray(size)
    for (i in indices) out[i] = this[i].toFloat()
    return out
}

fun l2Norm(a: FloatArray): Float {
    var s = 0f
    for (v in a) s += v * v
    return sqrt(s)
}

/**
 * Cosine similarity for two **same-dimension** embedding vectors.
 * If dimensions differ, uses the shared prefix and logs are expected at call site.
 */
fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    val n = minOf(a.size, b.size)
    if (n == 0) return -1f
    var dot = 0.0
    var na = 0.0
    var nb = 0.0
    for (i in 0 until n) {
        val x = a[i].toDouble()
        val y = b[i].toDouble()
        dot += x * y
        na += x * x
        nb += y * y
    }
    val denom = sqrt(na) * sqrt(nb)
    if (denom <= 0.0) return -1f
    return (dot / denom).toFloat().coerceIn(-1f, 1f)
}

/** First [take] values for Logcat; full vector lives in memory / Room BLOB. */
fun formatEmbeddingPreview(embedding: FloatArray, take: Int = 8): String {
    if (embedding.isEmpty()) return "[] (0 dims)"
    val n = minOf(take, embedding.size)
    val head = buildString {
        append("[")
        for (i in 0 until n) {
            if (i > 0) append(", ")
            append("%.6f".format(embedding[i]))
        }
        if (embedding.size > n) append(", …")
        append("] (").append(embedding.size).append(" dims)")
    }
    return head
}
