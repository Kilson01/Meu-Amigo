# Grande Meu Amigo — agente Android

Projeto Android nativo para sincronizar, com autorização explícita, apenas informações técnicas básicas do dispositivo: fabricante/modelo, bateria, carregamento, tipo de rede e hora da última sincronização.

## Antes de compilar: confirmar Firebase

1. O ficheiro `app/google-services.json` já está incluído e corresponde ao projeto `meu-amigo-274ba` e ao pacote `com.grandemeuamigo.agente`.
2. No Firebase Console, confirma que Authentication > Sign-in method > Email/Password está ativo e cria uma conta de teste autorizada.
3. Confirma que o Realtime Database está criado e que a URL no ficheiro corresponde ao teu banco.
4. Configura regras de segurança para cada utilizador só poder ler/escrever os próprios dados. Não uses regras públicas.

Exemplo conceptual de regras (ajusta e testa no Firebase Rules Simulator):
- exigir `auth != null`;
- permitir acesso apenas a `users/$uid` quando `auth.uid == $uid`.

## Compilar sem computador

1. Extrai o ZIP no telemóvel.
2. Envia a pasta do projeto para um repositório GitHub com o ramo `main`.
3. No GitHub, abre Actions e executa `Build Agente APK` (ou faz push para `main`).
4. Quando terminar, abre a execução e descarrega o artifact `grande-meu-amigo-agente-apk`.
5. Extrai o artifact e instala o APK. O Android poderá pedir autorização para instalar aplicações desta origem.

## Utilização

1. Abre a aplicação.
2. Inicia sessão com a conta Firebase autorizada.
3. Toca em **Ativar sincronização**.
4. Para a qualquer momento, toca em **Parar sincronização** ou termina a sessão.

O WorkManager tem intervalo periódico mínimo de 15 minutos; o Android decide o momento exato da execução conforme bateria e otimizações do sistema.

## Limites e privacidade

Este projeto não oculta o ícone, não recolhe mensagens, notificações, fotografias, áudio, localização ou ficheiros, e não permite controlo remoto do dispositivo. A sincronização é iniciada pelo utilizador na interface. Para funcionar, o Firebase tem de estar configurado e as regras de segurança têm de estar corretas.
