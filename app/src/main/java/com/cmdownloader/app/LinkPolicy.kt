package com.cmdownloader.app

import java.net.URI
import java.util.Locale

object LinkPolicy {
    private val blocked = """netflix.com nflxvideo.net nflxext.com nflximg.net primevideo.com amazonvideo.com amazon.com amazon.com.br disneyplus.com disney-plus.net starplus.com hulu.com max.com hbomax.com hbo.com hbo.com.br paramountplus.com peacocktv.com tv.apple.com apple.com globoplay.globo.com globosatplay.globo.com telecine.com.br crunchyroll.com funimation.com mubi.com looke.com.br pluto.tv tubitv.com tubi.tv viki.com rakuten.tv starz.com discoveryplus.com directvgo.com sky.com.br plex.tv uolplay.com.br vix.com clarotvmais.com.br claro.com.br sbtvideos.com.br sbt.com.br canalplus.com nowonline.com.br mgmplus.com amcplus.com criterionchannel.com shudder.com curiositystream.com viaplay.com britbox.com acorn.tv adrenalina.com.br""".split(" ")
    private fun matches(host: String, domain: String) =
        host == domain || host.endsWith(".$domain")

    fun error(raw: String): String? {
        val uri = try { URI(raw) } catch (_: Exception) { return "Link inválido." }
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return "Link inválido."
        if (uri.scheme?.lowercase(Locale.ROOT) != "https" || uri.rawUserInfo != null)
            return "Use um link HTTPS sem credenciais."
        if (blocked.any { matches(host, it) })
            return "Plataforma de filmes ou séries bloqueada."
        val path = (uri.path ?: "").lowercase(Locale.ROOT).trimEnd('/')
        if (matches(host, "youtube.com") && listOf("/movies", "/feed/storefront").any {
            path == it || path.startsWith("$it/")
        }) return "Conteúdo de filmes ou séries bloqueado."
        return null
    }
}
