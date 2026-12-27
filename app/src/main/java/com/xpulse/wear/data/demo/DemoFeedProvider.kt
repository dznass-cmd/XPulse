package com.xpulse.wear.data.demo

import com.xpulse.wear.data.model.TweetItem

object DemoFeedProvider {
    fun sampleTweets(nowMillis: Long = System.currentTimeMillis()): List<TweetItem> {
        val minute = 60_000L
        val hour = 60L * minute
        return listOf(
            TweetItem(
                id = "demo-1",
                authorName = "Samsung Brasil",
                handle = "SamsungBrasil",
                text = "Dica para Galaxy Watch 7: gire a borda sensível ao toque para rolar rapidamente a sua timeline sem cobrir a tela AMOLED.",
                publishedAtMillis = nowMillis - 4 * minute,
                url = "https://x.com/SamsungBrasil/status/demo1",
                feedLabel = "Demo • Tech",
                hasMedia = true,
                isRead = false
            ),
            TweetItem(
                id = "demo-2",
                authorName = "Android Developers",
                handle = "AndroidDev",
                text = "Wear OS com Jetpack Compose + WorkManager garante sincronização confiável em segundo plano preservando a bateria do relógio.",
                publishedAtMillis = nowMillis - 23 * minute,
                url = "https://x.com/AndroidDev/status/demo2",
                feedLabel = "Demo • Dev",
                isRead = false
            ),
            TweetItem(
                id = "demo-3",
                authorName = "Radar Tech BR",
                handle = "radartech_br",
                text = "Resumo do dia: inteligência artificial local em dispositivos vestíveis acelera alertas inteligentes e leitura rápida no pulso.",
                publishedAtMillis = nowMillis - 1 * hour - 12 * minute,
                url = "https://x.com/radartech_br/status/demo3",
                feedLabel = "Demo • Notícias",
                isRetweet = true,
                isRead = false
            ),
            TweetItem(
                id = "demo-4",
                authorName = "Tempo Agora",
                handle = "tempoagora_br",
                text = "Previsão para esta tarde em São Paulo: céu parcialmente nublado, 26°C e vento leve. Sem previsão de chuva até as 19h.",
                publishedAtMillis = nowMillis - 2 * hour - 45 * minute,
                url = "https://x.com/tempoagora_br/status/demo4",
                feedLabel = "Demo • Clima",
                isRead = true
            ),
            TweetItem(
                id = "demo-5",
                authorName = "XPulse Watch",
                handle = "xpulse_app",
                text = "Como usar feeds reais do X: toque em Configurar e adicione uma URL RSS ou JSON do RSSHub, Nitter, RSS.app ou do seu servidor próprio.",
                publishedAtMillis = nowMillis - 5 * hour,
                url = "https://x.com/xpulse_app/status/demo5",
                feedLabel = "Demo • Guia",
                isReply = false,
                isRead = true
            ),
            TweetItem(
                id = "demo-6",
                authorName = "Café & Código",
                handle = "cafeecodigo",
                text = "Dica rápida: você também pode enviar uma URL de feed direto pelo PC via adb:\nadb shell am start -a android.intent.action.VIEW -d \"xpulse://add-feed?url=SUA_URL\"",
                publishedAtMillis = nowMillis - 9 * hour,
                url = "https://x.com/cafeecodigo/status/demo6",
                feedLabel = "Demo • Dica",
                isRead = true
            )
        )
    }
}
