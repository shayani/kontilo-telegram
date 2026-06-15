# kontilo-telegram

App Android que lê notificações do sistema, filtra por aplicativo de origem,
e encaminha automaticamente para um chat/grupo do Telegram configurável.

Desenvolvido para Android 16 (API 36) — Samsung S23 5G / One UI 8.5.

## Pré-requisitos

- Android 16+
- Bot do Telegram criado via [@BotFather](https://t.me/BotFather)

## Compilar

```bash
./build-apk.sh
```

APK gerado em `apk-output/`.

## Configuração

1. Conceda permissão de acesso a notificações:
   **Config → Acessar Notificações → ativar "kontilo-telegram"**

2. No app:
   - Cole o Bot Token e o Chat ID
   - Toque **Salvar** e depois **Testar**
   - Toque **Selecionar Apps** → ative WhatsApp, Clima etc.

## Estrutura

```
kontilo-telegram/
├── app/src/main/java/com/kontilo/telegram/
│   ├── MainActivity.kt
│   ├── data/
│   │   ├── NotificationEvent.kt
│   │   └── db/
│   ├── network/
│   │   ├── TelegramApi.kt
│   │   └── TelegramClient.kt
│   ├── service/
│   │   └── NotificationForwarder.kt
│   ├── ui/
│   │   ├── AppListScreen.kt
│   │   └── MainScreen.kt
│   └── viewmodel/
│       ├── AppListViewModel.kt
│       └── MainViewModel.kt
├── Dockerfile
└── build-apk.sh
```
