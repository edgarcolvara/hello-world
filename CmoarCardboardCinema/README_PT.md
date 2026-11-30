# Cmoar VR Cinema — reconstrução independente para Android 17

## O que é entregue
- APK Android 17 / API 37, Java + Android WebView, sem bibliotecas nativas de 32 bits.
- Modo Cardboard dividido em duas vistas, com leitura do sensor de rotação.
- Reprodução de vídeos 2D, 3D SBS e 3D Over/Under.
- Importação de OBB ou ZIP através do seletor de ficheiros.
- OBB compatível versionCode 38 com o vídeo de demonstração 3D SBS extraído do pacote original.

## Limites de recuperação
Esta é uma reconstrução independente. Não converte o motor Unity 2017 original nem recupera integralmente os ambientes, cenas, modelos, menus ou funcionalidades proprietárias. O conteúdo recuperável e utilizável nesta versão é o vídeo original `assets/3dSBS.mp4`, extraído do OBB enviado. Outros vídeos locais podem ser abertos pelo seletor.

## Utilização
1. Instalar o APK.
2. Abrir a aplicação.
3. Premir **Importar OBB / ZIP do Cmoar** e escolher o ficheiro `main.38.com.Cmoar.CmoarVirtualCinemaPro.obb`.
4. A demonstração 3D SBS é extraída para o armazenamento privado da aplicação.
5. Premir **Entrar no Cardboard** e colocar o telemóvel no visor.

Também é possível copiar o OBB para `Android/obb/com.Cmoar.CmoarVirtualCinemaPro/`; o APK procura automaticamente os ficheiros `main.38...` e `main.37...`.

## Compilação
Usa JDK 21, Android SDK Platform 37 e Gradle 9.6.0:
`gradle assembleDebug`

A compilação e assinatura podem ser verificadas pelo workflow GitHub Actions. A validação do pacote não substitui um teste físico num Galaxy S25 Ultra.
