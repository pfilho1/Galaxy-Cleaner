# Galaxy Cleaner 0.2 — análise ampliada

**Objetivo:** atender ao pedido de subseção para fotos, documentos, backups e outros arquivos, com prévia e explicação de origem.
**Especificação:** android-storage-next-version.md e pedido do usuário de 10/11/2026.

## Decisões
- Seção independente “Análise do armazenamento”, preservando a revisão existente de WhatsApp e Downloads.
- Leitura de pastas públicas padrão, Android/media e pastas de backup reconhecidas. Sistema, Android/data, Android/obb e dados privados ficam fora.
- Classificação por tipo, política de exclusão e origem inferida pelo caminho. Não afirmar quem criou/baixou um arquivo apenas por seu nome.
- Fotos, vídeos, áudios e documentos reconhecidos: prévia, seleção individual e confirmação de exclusão permanente. Backups, bancos, credenciais, configurações, marcadores e tipos desconhecidos: metadados/consulta e exclusão bloqueada.
- Imagem, áudio, vídeo, PDF e texto simples: prévia interna quando suportada pelo Android. Demais documentos reconhecidos: visualizador externo com autorização de leitura temporária. Falha de prévia não significa arquivo descartável.
- Mesma proteção central no diagnóstico, na prévia e antes de apagar. A revisão antiga também recebe a lista ampliada de proteção.
- Nenhuma inferência de backup na nuvem, atividade atual de outro app ou duplicidade.

## Execução
- [x] Testes de inventário: pastas padrão, origem, tipos, proteção e separação entre ler e excluir.
- [x] Implementar inventário e exclusão restrita no core; verificar testes.
- [x] Implementar seção Android e tela de prévia; testar confirmação e bloqueios em simulação.
- [x] Compilar 0.2, executar testes/lint e conferir assinatura.
- [x] Preparar APK e relatório das pastas/tipos/restrições, com limites da validação.

## Verificação e decisões da execução
- Seis testes novos de inventário, cinco testes antigos do core e nove testes Android distintos: vinte casos distintos, vinte e nove execuções somando debug/release, sem falhas e sem testes ignorados.
- Teste de integração da política antiga observado falhando antes de consultar a política do inventário; corrigido na análise e revalidação da exclusão.
- Revisão independente confirmou a origem como inferência explícita e não encontrou outro bypass concreto. Identificou falta de altura na orientação horizontal. Teste com lista preenchida confirmou falha sem a adaptação; passou com cabeçalho/resumo/status ocultos em paisagem, preservando filtros, lista e confirmação.
- Build final `build-local.ps1 -Verify`: sucesso; lint zero erros, 47 avisos (45 de textos em português sem recursos de tradução, um de regras modernas de backup e um recomendando ExifInterface AndroidX). Sem ocultação dos avisos.
- APK v2 assinado, versão 0.2.0, versionCode2, mesmo certificado da versão 0.1; manifesto permanece com apenas MANAGE_EXTERNAL_STORAGE, sem INTERNET.
- Ruling: backups/dados sensíveis mostram somente metadados, sem compartilhar seu conteúdo, mesmo que um visualizador externo pudesse abri-los. Isso protege conteúdo restaurável; uma futura ferramenta de restauração seria outro escopo.
- Ruling: nomes/pastas/formatos permitem sinalizar backup provável e origem pela localização, sem comprovar qual app criou um arquivo. Downloads informa explicitamente que o app de origem não foi identificado.
- Tipos desconhecidos, configurações e possíveis temporários sem regra específica não são oferecidos para exclusão; arquivos compactados genéricos podem conter backups não reconhecidos e exigem revisão humana.
- Nenhum aparelho conectado ao ADB. Reprodução real, codecs, PDFs, visualizadores externos, concessão real de permissão e ciclo de vida de mídia ainda requerem validação em aparelho. Robolectric substitui somente a consulta de permissão do sistema; os testes de arquivos usam temporários reais.
