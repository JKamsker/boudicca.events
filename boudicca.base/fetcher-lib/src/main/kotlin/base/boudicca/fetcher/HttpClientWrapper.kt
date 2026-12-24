package base.boudicca.fetcher

interface HttpClientWrapper {
    fun doGet(url: String): Pair<Int, String>

    fun doGet(
        url: String,
        headers: Map<String, String>,
    ): Pair<Int, String> = if (headers.isEmpty()) doGet(url) else throw UnsupportedOperationException("this client does not support custom headers")

    fun doPost(
        url: String,
        contentType: String,
        content: String,
    ): Pair<Int, String>
}
