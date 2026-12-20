# Armazenamento Android e proposta para Galaxy Cleaner 0.2

Levantamento de 10/11/2026. Referência para o Galaxy S25 Ultra e o Redmi Note 10S, respeitando a versão do Android e as permissões efetivamente concedidas. Inclui a pesquisa e as decisões da implementação 0.2, ampliadas após o pedido do usuário de subseção com prévias e identificação da origem.

## 1. O que sabemos e o que depende do aparelho

Android define diretórios públicos convencionais, mas fabricantes e aplicativos podem criar outros caminhos. Uma pasta pode não existir, estar vazia ou estar inacessível: são três resultados diferentes. Os nomes apresentados pelo gerenciador podem ser traduzidos, enquanto os nomes físicos permanecem em inglês. `Download` normalmente é singular.

`/storage/emulated/0` e `/sdcard` frequentemente representam o mesmo armazenamento compartilhado do usuário principal. Não são dois conjuntos de arquivos; a análise deve evitar contagem duplicada e obter o volume pelas APIs, em vez de pressupor um caminho universal. Outros usuários, perfis de trabalho, cartões SD e armazenamento de apps clonados exigem tratamento próprio.

O levantamento não é um inventário dos celulares: nenhum aparelho estava conectado para confirmar quais pastas e arquivos existem neles.

## 2. Pastas públicas e política proposta

Os caminhos abaixo são relativos ao armazenamento compartilhado. A política é uma decisão proposta para nosso app, não uma afirmação de que o Android proíbe o dono de apagar seus próprios arquivos.

| Pasta ou grupo | Conteúdo esperado | Tratamento proposto na 0.2 |
|---|---|---|
| `Download` | Instaladores, documentos, arquivos compactados e downloads | Analisar; permitir revisão dos itens já elegíveis, com bloqueio de arquivos protegidos |
| `DCIM`, incluindo `Camera` | Fotos e vídeos da câmera | Medir, prévia quando suportada e exclusão individual com confirmação |
| `Pictures` | Imagens salvas e capturas | Medir e classificar; revisão manual, sem chamar capturas de lixo |
| `Pictures/Screenshots`, e variantes encontradas em `DCIM` | Capturas de tela | Identificar subcategoria sem contar novamente o total da pasta mãe |
| `Movies` | Vídeos e gravações de tela, conforme o app/fabricante | Prévia quando suportada e exclusão manual com confirmação |
| `Music` | Música e áudio pessoal | Ouvir quando suportado e excluir somente após seleção/confirmacão |
| `Documents` | PDFs, planilhas, textos, digitalizações | PDF/texto internos, outros formatos em visualizador; proteger configurações e credenciais |
| `Recordings` e pastas de gravação detectadas | Gravações de voz e possivelmente chamadas | Conteúdo pessoal para revisão manual; `Recordings` é uma convenção oficial a partir da API 31 |
| `Podcasts`, `Audiobooks` | Áudio offline | Medir e permitir revisão de formatos de áudio reconhecidos |
| `Alarms`, `Ringtones`, `Notifications` | Sons usados pelo usuário e apps | Somente diagnóstico; remover pode alterar alarmes e notificações |
| `Android/media` | Mídias públicas organizadas por aplicativo | Totais por pasta; regras específicas por app; não tratar o diretório inteiro como cache |
| Mídias do WhatsApp já suportadas | Figurinhas, imagens, vídeos, áudios e mensagens de voz | Manter revisão e confirmação individual; explicar o efeito nas conversas |
| Pastas legadas de aplicativos | Conteúdo com organização antiga | Identificar origem quando possível; não presumir que sejam restos inúteis |
| Pastas de backup do fabricante ou de outros apps | Cópias para restauração | Proteger, mesmo que antigas ou muito grandes |

`Camera`, pastas de gravação de tela e caminhos de fabricantes não são universais. Pastas extras devem ser descobertas ou cadastradas por regras verificadas, sem criar diretórios durante a análise.

Fonte das convenções: [Android Environment](https://developer.android.com/reference/android/os/Environment).

## 3. O que aplicativos de limpeza costumam remover

| Tipo | Exemplos | Condição necessária e efeito possível |
|---|---|---|
| Cache reconhecido | Arquivos temporários gerenciados pelo app, prévias, recursos baixados novamente | Precisa de origem conhecida. Pode ser recriado; a próxima abertura pode ficar mais lenta |
| Temporários e transferências incompletas | `.tmp`, `.temp`, `.part`, `.crdownload` | Extensão é apenas indício. Pode haver download, gravação ou edição em andamento |
| Relatórios de diagnóstico | `.log`, relatórios de erro e falha | Podem ser úteis para suporte ou auditoria; analisar contexto e idade |
| Miniaturas | Caches de prévias, às vezes em `.thumbnails` | Local e implementação variam. Não são as fotos originais; podem ser recriados e consumir espaço novamente |
| Instaladores baixados | `.apk`, `.apks`, `.xapk` | São arquivos do usuário: revisar necessidade de reinstalação, cópia offline e origem |
| Downloads antigos | PDFs, ZIPs, arquivos de mídia | Antigo não significa inútil; revisão obrigatória |
| Arquivos grandes | Vídeos, ZIPs, filmes, exportações | Tamanho é critério de apresentação, não de exclusão |
| Mídias de mensageiros | Áudios, vídeos, imagens e figurinhas | São conteúdo do usuário, não cache garantidamente descartável |
| Restos de apps desinstalados | Pastas possivelmente associadas a pacotes removidos | É necessário verificar propriedade e visibilidade dos pacotes; o nome da pasta sozinho não prova abandono |
| Duplicados | Cópias idênticas em alguns produtos | Fora do nosso escopo por decisão do usuário, inclusive análise de fotos semelhantes |
| Apps pouco usados | Sugestões de desinstalação ou arquivamento | Operação própria do sistema, diferente de apagar arquivos de um diretório |
| Cópias locais com backup na nuvem | Fotos já salvas numa conta | Precisa confirmar o backup pelo serviço responsável; nosso app offline não pode presumir essa condição |

Referências: [Files do Google — limpeza e categorias relacionadas](https://support.google.com/files/answer/9713869?hl=pt-BR), [SD Maid SE — recursos](https://github.com/d4rken-org/sdmaid-se), [SD Maid SE — AppCleaner](https://github.com/d4rken-org/sdmaid-se/wiki/AppCleaner), [Google Fotos — liberar espaço](https://support.google.com/photos/answer/6128843?co=GENIE.Platform%3DAndroid&hl=pt-BR).

## 4. Cache não é o mesmo que dados de aplicativo

O Android diferencia limpar cache, que remove dados temporários, de limpar armazenamento/dados, que apaga os dados persistentes do app. Esta última ação pode eliminar sessões, configurações e conteúdo que não esteja salvo em outro lugar. Nosso produto não deve realizar essa ação como se fosse limpeza de cache.

Arquivos dentro de uma pasta com nome `cache` não recebem automaticamente garantia de que são descartáveis. Precisamos conhecer o aplicativo, o caminho e a função dos arquivos.

A limpeza de cache pode liberar espaço temporariamente, mas não é promessa de desempenho ou bateria melhores. O Android também gerencia caches; apagá-los repetidamente pode obrigar recriação e novos downloads.

[Ajuda do Android](https://support.google.com/android/answer/7431795?hl=pt-BR), [armazenamento específico de aplicativos](https://developer.android.com/training/data-storage/app-specific).

## 5. O que o Galaxy Cleaner deve bloquear

Não existe uma lista de extensões que garanta identificar todos os arquivos importantes. A regra implementável é: o aplicativo bloqueia classes de alto risco e não oferece conteúdo desconhecido para exclusão automática. Uma confirmação não transforma um arquivo desconhecido em seguro.

### Sistema e dados privados
- Partições e componentes de inicialização, sistema e hardware, incluindo `system`, `vendor`, `product`, `boot`, `init_boot`, `odm` e equivalentes. Não fazem parte da limpeza do armazenamento compartilhado.
- Dados privados em `/data/user`, `/data/data`, `/data/system` e locais equivalentes. Não tentar contornar a proteção do Android.
- `Android/data` e `Android/obb`: excluir da varredura recursiva e da exclusão. Podem conter dados persistentes ou recursos necessários a apps/jogos. Restrição de acesso não deve ser contornada.

Referências: [partições Android](https://source.android.com/docs/core/architecture/partitions), [restrições do Android 11](https://developer.android.com/about/versions/11/privacy/storage).

### Conteúdo para restauração, continuidade e segurança
- Bancos persistentes `.db`, `.sqlite`, `.sqlite3`, seus arquivos auxiliares `-wal`, `-shm` e journals associados.
- Bancos e backups de mensageiros, incluindo `msgstore*`, arquivos `.crypt*` e pastas `Databases`/`Backups` quando identificadas.
- Cópias de recuperação, exportações de autenticadores, cofres de senhas, certificados e chaves. Exemplos que merecem bloqueio conservador: `.kdbx`, `.p12`, `.pfx`, `.pem`, `.key`. Esses exemplos não cobrem todos os formatos.
- Contatos e calendários exportados, por exemplo `.vcf` e `.ics`, tratados como documentos pessoais protegidos.
- Credenciais, configurações e progresso de apps/jogos; não limpar dados do aplicativo para obter espaço.
- Arquivos e pastas excluídos da limpeza pelo usuário.

Essas são decisões conservadoras do Galaxy Cleaner. Um arquivo com extensão de banco pode ser regenerável em algum app, mas isso não será presumido.

### Marcadores, arquivos em uso e conteúdo ambíguo
- `.nomedia`: instrui a indexação de mídia; não é lixo e pode ocupar quase nada. Sua remoção pode fazer conteúdo aparecer na galeria.
- Arquivos de configuração e bloqueio, diretórios ocultos e arquivos sem origem conhecida: preservar até existir regra específica validada.
- Downloads, gravações ou edições em andamento: não sugerir exclusão como temporário seguro. Idade não comprova ausência de uso.
- Itens que mudaram após a análise, links simbólicos, caminhos fora das raízes aprovadas e erros de permissão: bloquear a operação.
- Pastas principais e exclusão recursiva de diretórios: não oferecer; trabalhar com arquivos revisados.

Função do marcador: [MediaStore.MEDIA_IGNORE_FILENAME](https://developer.android.com/reference/android/provider/MediaStore#MEDIA_IGNORE_FILENAME).

### Fotos, vídeos e documentos pessoais
Não são essenciais ao funcionamento do Android, mas podem ser insubstituíveis. Após o pedido do usuário de ver o que será excluído, a versão 0.2 permite seleção e confirmação individual de formatos pessoais reconhecidos. Backups, credenciais, configurações e outros bloqueios têm prioridade sobre o tipo e a localização.

Backups em ZIPs genéricos ou exportações em JSON podem não ser reconhecidos pelo nome. Portanto, nenhum classificador local pode garantir que todo arquivo importante foi identificado. A interface deve mostrar “desconhecido” em vez de “seguro”.

## 6. Acesso real e diferenças entre limpadores

`MANAGE_EXTERNAL_STORAGE`, já solicitado na versão 0.1, dá acesso amplo ao armazenamento compartilhado, inclusive `Android/media`, mas não dá acesso irrestrito aos dados privados de outros apps. Não é root.

Alguns limpadores usam acessibilidade para abrir configurações e acionar a limpeza de cache; outros oferecem modos com ADB, Shizuku ou root. Produtos pré-instalados também podem ter privilégios que um APK comum não possui. Não devemos prometer os mesmos resultados apenas copiando a lista de pastas.

Proposta 0.2: nenhuma automação por acessibilidade, nenhum root ou Shizuku. Para caches privados, oferecer orientação ou abertura de configurações do sistema, sem alegar que foram analisados individualmente. Não abrir nem acionar “Limpar dados” automaticamente.

Referências: [acesso a todos os arquivos](https://developer.android.com/training/data-storage/manage-all-files), [AppCleaner e acessibilidade](https://github.com/d4rken-org/sdmaid-se/wiki/AppCleaner).

## 7. Proposta concreta para a versão 0.2

### Alternativas consideradas
1. **Diagnóstico amplo com proteção — alternativa inicial.** Ampliar a leitura das pastas públicas e manter exclusão nas áreas anteriormente aprovadas. Menor risco; fotos/documentos novos ficariam apenas para consulta.
2. **Gerenciador amplo com exclusão manual — escolhido pelo pedido seguinte do usuário.** Criar subseção de análise de fotos, documentos, backups e outros arquivos, com prévia quando possível e identificação de origem. Conteúdo pessoal de tipos reconhecidos pode ser selecionado e excluído com confirmação; backups e dados essenciais permanecem bloqueados.
3. **Limpeza profunda de dados de apps.** Exigiria outro modelo de permissões, dependências e testes. Não recomendada para esta versão.

### Comportamento proposto
- Tela **Diagnóstico do armazenamento**, separada da lista de arquivos que podem ser apagados.
- A 0.2 mostra totais lógicos no filtro atual, número de arquivos, ordenação por tamanho e faixas de idade. O caminho e a origem aparecem por arquivo. Um painel de totais por pasta e de ocupação real do volume é uma possibilidade posterior; áreas não acessíveis não são chamadas de lixo.
- Cada arquivo mostra seu tipo, origem pela pasta, tamanho, data de modificação e explicação. A seleção fica disponível para revisão permitida; proteção, possível temporário e tipo desconhecido impedem selecionar. Áreas sem acesso geram avisos.
- Cada sugestão explica o motivo: instalador baixado, arquivo grande, mídia antiga ou possível temporário. Não apresentar “pode apagar com segurança” a partir de extensão/idade.
- Datas apresentadas como modificação. Não alegar que são data de criação ou último uso da mídia numa conversa.
- Exibir separadamente tamanho analisado, tamanho selecionado e tamanho efetivamente removido. Não somar conteúdo protegido como “espaço recuperável”.
- Pastas sobrepostas e caminhos equivalentes são contados uma única vez. Leituras interrompidas ou limitadas mostram “análise parcial”.
- Nenhuma seleção inicial, execução agendada, detecção de duplicados, comparação de fotos ou exclusão automática.
- Lista de proteção deve ser verificada na análise, na prévia e novamente antes da exclusão. Novas raízes para diagnóstico não entram automaticamente na lista de raízes onde apagar é permitido.
- Proteção de favoritos é uma possibilidade futura, ainda não incluída na 0.2.

### Lixeira
Uma lixeira própria é uma opção posterior, não uma garantia já disponível. Mover arquivos dentro do mesmo volume normalmente não libera o espaço esperado até esvaziar a lixeira. Mídias registradas podem usar mecanismos próprios do Android; cobertura e restauração precisam de testes separados. A 0.1 apaga permanentemente.

### Verificações antes de entregar uma nova versão
- Testes de classificação e proteção, inclusive prioridade de bloqueio em subpastas e nomes genéricos.
- Testes de separação entre permissão de analisar e permissão de apagar.
- Totais sem dupla contagem, volume parcialmente acessível, pastas ausentes e limite de itens.
- Arquivos alterados, caminho redirecionado e cancelamento de operações.
- Testes de interface e instalação no Redmi de teste; depois validar o Samsung sem usar conteúdo importante como material de teste.

## 8. Situação do projeto

O APK 0.1 tinha mídias específicas do WhatsApp e Downloads. Após o levantamento, o usuário solicitou explicitamente a nova subseção, prévias e identificação da origem. A implementação 0.2 será registrada em docs/plan-v02.md. A classificação de origem será baseada no caminho e identificada como inferência de localização, nunca como autoria comprovada.

Na 0.2, a nova seção é aberta pelo botão **Fotos, documentos, backups e outras pastas** na tela inicial. O usuário toca em **Analisar pastas públicas**, usa **Ver** para o conteúdo/explicação e seleciona individualmente arquivos elegíveis. Backups e credenciais mostram apenas metadados, sem abrir nem compartilhar seu conteúdo. Instaladores mostram metadados e não disparam instalação pela prévia. A exclusão permanece permanente, sem lixeira. Reprodução real, codecs e interface ainda precisam de teste no aparelho.
