# Galaxy Cleaner 0.2.0

Primeira versão para teste pessoal, em português, para o Galaxy S25 Ultra (Android 11 ou superior). Sem anúncios, assinatura, conta ou permissão de internet.

## Instalação e uso
1. Copie `dist/Galaxy-Cleaner-0.2.0.apk` para o celular e abra o arquivo. Autorize a instalação por essa origem se o Android solicitar.
2. Abra **Galaxy Cleaner** e toque em **Permitir acesso aos arquivos**. Na tela do Android, ative o acesso para gerenciar arquivos e volte ao aplicativo.
3. Toque em **Analisar WhatsApp e Downloads**. O filtro inicial mostra arquivos modificados há mais de 30 dias. Você pode mudar a idade e a categoria.
4. Use **Ver** para conferir o conteúdo. Imagens têm prévia interna estática; documentos, áudios e vídeos abrem em um visualizador instalado. Se abrir um APK, o Android pode mostrar a tela de instalação; isso não é necessário para a limpeza.
5. Marque individualmente o que deseja apagar. Confira o total e toque em **Revisar exclusão**. A confirmação final diz **Excluir permanentemente**. **Não há lixeira ou desfazer.**

Nada vem selecionado. Mudar filtros limpa a seleção. Cancelar a confirmação mantém todos os arquivos. Nenhuma busca por duplicados ou fotos parecidas é feita.

## Nova seção de análise ampliada
Toque em **Fotos, documentos, backups e outras pastas** e depois em **Analisar pastas públicas**. A análise inclui as pastas padrão acessíveis de fotos, vídeos, música, documentos, gravações, Android/media e pastas de backup reconhecidas. Não inclui sistema, Android/data ou Android/obb.

Use **Ver** para conferir tipo, tamanho, data, caminho e origem inferida pela localização. Um arquivo em Downloads informa que o aplicativo responsável pelo download não foi identificado; o nome sozinho não é usado para inventar uma origem. Backups mostram que a classificação é provável, baseada na pasta/nome/formato.

Imagens têm prévia estática interna; vídeo e áudio usam os codecs do Android, com reprodução iniciada pelo usuário; PDFs têm navegação de páginas e texto simples mostra até 16 mil caracteres. Outros documentos/arquivos compactados reconhecidos podem abrir em um visualizador externo, com acesso temporário de leitura. Um formato sem prévia não significa arquivo descartável.

Backups, bancos de dados, marcadores, configurações, contatos, credenciais, itens desconhecidos e possíveis temporários sem regra validada não podem ser selecionados nesta seção. Backups e dados sensíveis mostram somente metadados e não são compartilhados com visualizadores. Fotos/documentos elegíveis podem ser apagados somente após seleção e confirmação permanente. As mesmas proteções são aplicadas à revisão antiga.

Veja o levantamento completo e as referências em `docs/android-storage-next-version.md`.

## Revisão específica de WhatsApp e Downloads
- `Android/media/com.whatsapp/WhatsApp/Media`: pastas WhatsApp Stickers, Images, Video, Audio e Voice Notes.
- As mesmas pastas no caminho legado `WhatsApp/Media`.
- `Download` e suas subpastas no armazenamento interno.

Nesta revisão específica, arquivos ocultos, backups e dados protegidos são ignorados. Na análise ampliada, os metadados de backups podem aparecer, com exclusão e abertura do conteúdo bloqueadas. O aplicativo não lê bancos de mensagens, não acessa Android/data e não limpa caches privados de outros aplicativos. A análise ampliada pode identificar mídias do WhatsApp Business pela pasta em Android/media; não há varredura do cartão SD nesta versão.

Arquivos antigos não são necessariamente lixo. A data é a última modificação, não o último uso numa conversa. Excluir uma mídia pode impedir sua abertura no WhatsApp. Backups adicionais guardados em Downloads com nomes genéricos podem não ser reconhecidos: revise documentos e arquivos compactados antes de selecionar.

## Privacidade e limites
A permissão do Android é ampla, mas o código restringe a análise/exclusão às pastas acima. Tudo é processado localmente. Ao usar um visualizador externo, o arquivo selecionado é compartilhado temporariamente com ele para leitura; o funcionamento desse outro aplicativo é independente.

Antes de apagar, localização, tamanho e data são verificados novamente. Arquivos alterados são recusados quando essas verificações detectam a mudança. Isso não é uma comparação criptográfica: conteúdo substituído preservando tamanho e data pode não ser detectado. Arquivos inacessíveis são relatados, e a análise para após 50.000 itens para limitar consumo.

O APK é uma compilação de desenvolvimento assinada, para teste pessoal. Não é uma publicação na Play Store e não tem relação oficial com Samsung ou WhatsApp. Permissões, reprodução de mídia, PDFs e abertura em visualizadores externos ainda precisam de validação no seu aparelho. Teste inicialmente com arquivos descartáveis.

## Projeto e compilação
Código Android em `app/src/main`, regras e testes de arquivos em `core/src`. Java 17, Gradle 8.11.1, Kotlin 2.1.20, Android SDK 35 e AGP 8.9.2.

Neste computador, as ferramentas portáteis ficam em `.tools`; nenhuma alteração permanente de PATH é necessária. Execute `powershell -ExecutionPolicy Bypass -File .\build-local.ps1 -Verify` para testes, lint e APK. O projeto também abre no Android Studio. Em outro computador, instale Java 17 e SDK 35 e use `gradlew.bat test :app:lintDebug :app:assembleDebug`.

Referências de implementação: [acesso ao armazenamento no Android](https://developer.android.com/training/data-storage/manage-all-files), [ContentProvider](https://developer.android.com/reference/android/content/ContentProvider), [testes Robolectric](https://robolectric.org/).
