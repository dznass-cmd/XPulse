# XPulse — Leitor de Tweets do X para Samsung Galaxy Watch 7

Aplicativo **Wear OS standalone** desenvolvido em **Kotlin** com **Jetpack Compose para Wear OS**, pensado para a tela circular AMOLED e a borda giratória sensível ao toque do **Samsung Galaxy Watch 7**.

Receba posts do X (Twitter) usando feeds **RSS / Atom / JSON** configuráveis (ex.: RSSHub, Nitter, RSS.app ou seu próprio servidor/ponte), já com **modo demonstração embutido** e **sincronização periódica com notificações**.

> English: [README.md](README.md)

## Recursos

- **App standalone para Wear OS** (funciona diretamente no relógio, sem exigir app companion no celular).
- **Visual AMOLED circular**: fundo preto puro (`#000000`), cartões de alto contraste, `TimeText` curvo, indicador de posição lateral e vinheta suave.
- **Suporte à coroa / borda giratória**: rolagem fluida com `ScalingLazyColumn` e `rotaryScrollable`.
- **Leitura completa do post**: avatar com iniciais, `@handle`, selos de `RT` / `Resposta` / `Mídia`, data/hora, fonte e alternância lido/não lido.
- **Parser multi-formato**:
  - RSS 2.0 (Nitter, RSS.app, RSSHub RSS, feeds padrão)
  - Atom XML
  - JSON Feed 1.1 (`items`)
  - Arrays JSON simples ou objetos com `tweets` / `data`
- **Modo Demo incluído**: posts de exemplo em português para testar imediatamente no relógio antes de adicionar URLs reais.
- **Cache HTTP condicional (`ETag` / `Last-Modified`)**: respostas `304 Not Modified` evitam download, parsing e escrita na memória flash do relógio.
- **Sincronização em segundo plano otimizada para bateria (`WorkManager`)**: intervalos configuráveis (`15 min`, `30 min`, `1 hora`, `3 horas` ou `Desativado`) com janela *flex*, exigência de rede e bateria não baixa, e backoff exponencial.
- **Notificações agrupadas e sem spam**: não dispara alertas na primeira sincronização ao vivo e agrupa notificações quando chegam vários posts juntos.
- **Localização PT-BR e EN** (`values-pt-rBR/` e `values/`).

## Como compilar

Requisitos: JDK 17+ e Android SDK (`platforms/android-36`, `build-tools/35.0.0`).

```bash
./gradlew testDebugUnitTest assembleRelease
```

O APK otimizado com R8 (~2,9 MB, assinado via `signing.properties` se existir ou com a chave debug para sideload local) é gerado em:

```text
app/build/outputs/apk/release/app-release.apk
```

Para publicação na Play Store, crie um arquivo `signing.properties` na raiz com o seu próprio keystore (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).

## Como instalar no Samsung Galaxy Watch 7 (via `adb`)

1. No relógio: **Configurações → Sobre o relógio → Informações do software → toque 7 vezes em "Versão do software"** para ativar as Opções de Desenvolvedor.
2. Em **Configurações → Opções de desenvolvedor**:
   - Ative **Depuração ADB**.
   - Abra **Depuração sem fio** (relógio e PC na mesma rede Wi-Fi).
3. Pareie e conecte pelo computador:
   ```bash
   adb pair <IP_DO_RELOGIO>:<PORTA_PAREAMENTO> <CODIGO>
   adb connect <IP_DO_RELOGIO>:<PORTA_CONEXAO>
   ```
4. Instale o APK otimizado:
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
5. Abra o **XPulse** na lista de apps do relógio.

## Como adicionar feeds reais do X (RSS ou JSON)

### Opção A — Direto no relógio
Abra **Configurar (ícone de engrenagem) → Adicionar feed** e digite, cole (pelo teclado do celular conectado) ou dite a URL.

### Opção B — Enviar a URL pelo PC via `adb` (mais rápido)
```bash
adb shell am start -a android.intent.action.VIEW -d "xpulse://add-feed?url=https://SUA_URL_DE_FEED"
```

### Exemplos de feeds suportados
- **RSSHub**: `https://<seu-rsshub>/twitter/user/<perfil>` (ou `?format=json`)
- **Nitter RSS**: `https://<instancia-nitter>/<perfil>/rss`
- **RSS.app**: URL RSS ou JSON gerada para o perfil/lista do X
- **JSON próprio**:
  ```json
  [
    {
      "id": "12345",
      "author": "Nome do Perfil",
      "handle": "usuario",
      "text": "Texto do tweet aqui",
      "url": "https://x.com/usuario/status/12345",
      "created_at": "2026-12-27T18:00:00Z",
      "is_retweet": false
    }
  ]
  ```

> **Observação:** feeds HTTP na rede local (ex.: `http://192.168.1.10:1200/...`) são permitidos pelo `network_security_config.xml`. Para feeds públicos na internet, prefira `https://`.
