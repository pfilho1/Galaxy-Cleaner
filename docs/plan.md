# Galaxy Cleaner Implementation Plan

**Goal:** APK instalável com análise e exclusão manual revisada.
**Architecture:** core Kotlin/JVM para regras, análise e exclusão; Activity Android para permissões e revisão.
**Tech Stack:** Kotlin 2.1.20, AGP 8.9.2, Gradle 8.11.1, SDK 35, Java 17.
**Spec:** design.md

- [x] Testar em diretórios reais: proteção de backups, raízes restritas, filtro de idade, seleção, arquivo alterado e confirmação cancelada.
- [x] Implementar core e executar os testes até passar.
- [x] Implementar interface, permissão, prévia e confirmação.
- [x] Compilar APK e executar lint, testes e revisão independente.
- [x] Preparar APK, código e instruções, registrando limites da validação.

Revisar especialmente revogação de permissão, arquivos que mudam após análise, links para fora das raízes, listas grandes e rotação/cancelamento da tela.

## Registro da execução
- Pasta inicialmente vazia; projeto criado no local solicitado, sem repositório Git preexistente.
- Regras do core: cinco testes observados falhando com implementação vazia; depois cinco aprovados.
- Fluxo Android: cancelamento, confirmação apenas da seleção, limpeza da seleção ao filtrar e explicação de permissão testados com Robolectric/API35.
- Consulta de permissão do sistema simulada por shadow específico, pois Robolectric 4.14 não implementa essa consulta do Android 15. Testes usam arquivos reais temporários; não demonstram concessão real da permissão no Samsung.
- Revisão independente encontrou diferença de resposta em MIME para arquivos existentes/inexistentes. Teste reproduziu FileNotFoundException antes da correção; após a correção, a consulta usa somente a extensão da URI, sem verificar disco ou permissão.
- Verificação completa: test, lintDebug e assembleDebug concluídos. Dez testes distintos; cinco testes Android executados nas variantes debug e release, totalizando quinze execuções. Zero falhas. Lint: zero erros e doze avisos (onze de internacionalização para interface apenas em português e um de regras de backup Android 12+; o app não mantém cópias de arquivos ou dados persistentes).
- APK copiado para dist/Galaxy-Cleaner-0.1.0.apk; assinatura APK v2 verificada, pacote br.com.galaxycleaner, versão 0.1.0, minSdk30/targetSdk35. Manifest final contém apenas MANAGE_EXTERNAL_STORAGE, sem INTERNET.
- Nenhum aparelho conectado ao ADB. Sem teste físico ou em emulador completo; permissões reais, abertura por visualizador externo, layout, links simbólicos e ciclo de vida durante exclusão ainda não foram exercitados em aparelho.
