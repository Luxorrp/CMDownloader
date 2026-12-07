# CM Downloader — Android 1.1

Projeto Android nativo em Kotlin. **Este pacote é código-fonte, não é um APK.**
Nome do app e nome de saída: CM Downloader / `CM Downloader.apk`.

## Gerar pelo GitHub Actions (sem instalar Android Studio)
1. Extraia este ZIP.
2. Crie um repositório no GitHub. Envie todos os arquivos, incluindo a pasta oculta `.github/workflows` (use Git local ou GitHub Desktop se necessário).
3. Na aba Actions, selecione "Gerar CM Downloader APK" e execute Run workflow, ou envie para main/master.
4. Se o workflow terminar com sucesso, abra a execução, baixe o artefato `CM-Downloader-APK` e extraia `CM Downloader.apk`.
5. Transfira para um dispositivo Android 10 ou superior. O APK de debug é assinado com chave de teste e não é adequado para publicação na Play Store.

## Compilar localmente
Requisitos: JDK 17, Gradle 8.9, Android SDK com plataforma 35 e Build Tools 35.0.0.
Abra no Android Studio ou execute `gradle :app:assembleDebug` na raiz.
No Windows, `Compilar-Windows.bat` executa a compilação e copia o APK com o nome correto.
Configure ANDROID_HOME ou local.properties (`sdk.dir=...`) para o SDK local.

## Recursos previstos
MP4, MP3, seletor de resolução, progresso, cancelamento, compartilhamento de links pelo Android e salvamento em Downloads/CM Downloader por MediaStore.
O filtro de domínio e caminhos usa a lista do VideoLivre 2.0. Aceita apenas HTTPS. Não contorna DRM, autenticação ou bloqueios de acesso.
O filtro analisa o link inicial; não garante bloquear redirecionamentos, domínios novos ou todo conteúdo de filmes/séries. A compatibilidade depende do yt-dlp e dos sites.
Downloads são executados no processo da atividade; não há serviço em primeiro plano. Mantenha o app aberto durante o download. Há atualização do motor yt-dlp pelo canal estável, com verificação automática antes de downloads do YouTube (no máximo uma atualização bem-sucedida a cada 24 horas) e botão de atualização manual. Se a atualização falhar, o aplicativo tenta baixar com o motor disponível e mostra a falha junto ao erro final. A atualização em andamento pode precisar terminar antes de o cancelamento surtir efeito.

## Estado e dependências
Projeto preparado sem Android SDK/Gradle neste ambiente, portanto **não compilado e não testado**.
As coordenadas e versão da biblioteca youtubedl-android (0.17.4) e a compatibilidade de suas APIs precisam ser confirmadas durante a primeira compilação.
Biblioteca: https://github.com/JunkFood02/youtubedl-android
Motor: https://github.com/yt-dlp/yt-dlp
FFmpeg: https://ffmpeg.org/
Consulte as licenças dos componentes antes de redistribuir binários; para publicação use uma chave de assinatura própria e verifique compatibilidade de bibliotecas nativas com seu dispositivo.

## Correção 1.1 — YouTube HTTP 400
- Normaliza links individuais youtu.be, watch, Shorts e live do YouTube para o endereço canônico, removendo parâmetros extras; playlists continuam desativadas.
- Atualiza o motor pelo método updateYoutubeDL da biblioteca, sem alterar o filtro de plataformas ou contornar autenticação/DRM.
- Mostra o erro com o trecho final de até 12.000 caracteres, selecionável para copiar, e distingue HTTP 400.
- Esta alteração tenta solucionar a hipótese de motor desatualizado. Não garante a correção de todos os erros do YouTube; versões recentes podem exigir componentes ou configurações adicionais, e o servidor pode recusar solicitações.
- A API da biblioteca e a execução da atualização não puderam ser verificadas neste ambiente. Compile e teste em Android antes de distribuir.
- Se o Android recusar a instalação por assinatura diferente, use a mesma chave de assinatura do APK anterior ou desinstale a versão anterior após salvar seus dados importantes.
