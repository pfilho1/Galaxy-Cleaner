# Galaxy Cleaner — primeira versão

Aplicativo Android nativo em Kotlin para uso pessoal no Galaxy S25 Ultra. Tudo é processado no aparelho, sem rede, anúncios, contas ou assinatura.

## Escopo aprovado na conversa
- WhatsApp: figurinhas, imagens, vídeos, áudios e mensagens de voz.
- Downloads: arquivos antigos, incluindo APKs e documentos.
- Revisão com tamanho, data e abertura do conteúdo; seleção explícita e confirmação antes de excluir.
- Sem detecção de duplicados e sem exclusão automática.
- Proteger backups e bancos de dados. Não prometer limpeza de caches privados.

## Decisões de implementação
Interface nativa em português, tema escuro, lista virtualizada. Primeiro filtro: arquivos com mais de 30 dias, configurável. Nenhum arquivo pré-selecionado. Alterar filtros limpa a seleção. Downloads e WhatsApp são as únicas raízes permitidas.

Acesso especial de gerenciamento de arquivos ativado manualmente nas configurações do Android. Necessário para analisar inclusive figurinhas e documentos não indexados. A permissão é ampla, mas o código limita as operações às raízes previstas. Alternativa de seleção de pastas foi descartada nesta primeira versão por restrições do Android na seleção de Downloads; MediaStore não cobre todos os arquivos desejados.

Varredura em segundo plano. Caminhos canônicos e links são verificados. Arquivos ocultos, pastas de backups, bases .db/.crypt e arquivos auxiliares são excluídos dos resultados. Exclusão revalida localização, tamanho e data contra o retrato revisado e relata falhas individualmente. Exclusão é permanente; o diálogo explicita isso e o efeito nas conversas do WhatsApp.

## Limites
Data significa última modificação; não identifica último uso pelo WhatsApp. Somente armazenamento interno e WhatsApp comum (pasta atual e legada). Testes JVM cobrem operações reais em diretórios temporários; instalação e permissões precisam ser validadas em aparelho Android.
