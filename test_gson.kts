import com.google.gson.Gson

data class DuckDuckGoResponse(
    val Abstract: String?,
    val AbstractURL: String?,
    val Answer: String?,
    val RelatedTopics: List<DuckDuckGoTopic>?
)

data class DuckDuckGoTopic(
    val Text: String?,
    val FirstURL: String?
)

fun main() {
    val json = """{"Abstract":"","AbstractURL":"","Answer":"System Context - Current Date & Time: 5/8/2026, 12:49:39 PM","RelatedTopics":[{"Text":"Speedtest by Ookla - The Global Broadband Speed Test","FirstURL":"https://www.speedtest.net/"}]}"""
    val gson = Gson()
    val response = gson.fromJson(json, DuckDuckGoResponse::class.java)
    println("Response: $response")
}
